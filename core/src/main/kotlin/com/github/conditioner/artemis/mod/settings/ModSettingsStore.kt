package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ScreenPosition
import java.io.IOException
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.HashMap
import java.util.Locale

object ModSettingsStore {
	fun load(mod: ConfigurableMod): SettingValues =
		load(Paths.get("Artemis", "settings"), mod)

	fun load(directory: Path, mod: ConfigurableMod): SettingValues {
		val defaults = mod.settings.defaults()
		val settings =
			guarded("load") {
				Files.createDirectories(directory)
				savedFile(directory, mod)?.let(::readSettings)
			} ?: HashMap()
		for ((lowercase, names) in defaults.keys.groupBy { it.lowercase(Locale.ROOT) }) {
			val key = names.singleOrNull() ?: continue
			for (legacy in listOf(lowercase, key.uppercase(Locale.ROOT)).distinct()) {
				if (key == legacy || !settings.containsKey(legacy)) continue
				if (!settings.containsKey(key)) settings[key] = settings[legacy]
				settings.remove(legacy)
			}
		}
		for ((key, fallback) in defaults) {
			val saved = settings[key]
			if (!settings.containsKey(key) || !isValid(saved, fallback)) settings[key] = fallback
		}
		return SettingValues(settings)
	}

	fun save(mod: ConfigurableMod) {
		save(Paths.get("Artemis", "settings"), mod)
	}

	fun save(directory: Path, mod: ConfigurableMod) {
		var temporary: Path? = null
		try {
			guarded("save") {
				val file = settingsFile(directory, mod.id)
				Files.createDirectories(directory)
				val snapshot = HashMap(mod.settings.values.asMap())
				val json = SettingsFormat.encode(snapshot)
				val pending = Files.createTempFile(directory, ".artemis-settings-", ".tmp")
				temporary = pending
				Files.newBufferedWriter(pending, Charset.defaultCharset()).use { it.write(json) }
				try {
					Files.move(
						pending,
						file,
						StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING,
					)
				} catch (_: AtomicMoveNotSupportedException) {
					Files.move(pending, file, StandardCopyOption.REPLACE_EXISTING)
				}
			}
		} finally {
			temporary?.let { pending ->
				guarded("remove temporary settings file") { Files.deleteIfExists(pending) }
			}
		}
	}

	private fun savedFile(directory: Path, mod: ConfigurableMod): Path? {
		val file = settingsFile(directory, mod.id)
		if (Files.exists(file)) return file
		val previous = mod.previousIds.map { settingsFile(directory, it) }.firstOrNull(Files::exists) ?: return null
		return guarded("rename $previous") { Files.move(previous, file) } ?: previous
	}

	private fun settingsFile(directory: Path, name: String?): Path {
		require(
			!name.isNullOrEmpty() && name != "." && name != ".." && '/' !in name && '\\' !in name
		) {
			"Mod name must be a single settings filename"
		}
		val root = directory.toAbsolutePath().normalize()
		val file = root.resolve("$name.config").normalize()
		require(root == file.parent) { "Settings file must stay in the settings directory" }
		return file
	}

	private fun readSettings(file: Path): HashMap<String, Any?> {
		val json = Files.newBufferedReader(file, Charset.defaultCharset()).use { it.readText() }
		return HashMap(SettingsFormat.decode(json))
	}

	private fun isValid(saved: Any?, fallback: Any?): Boolean {
		if (fallback == null) return true
		if (saved == null || !fallback.javaClass.isInstance(saved)) return false
		return when (saved) {
			is Double -> saved.isFinite()
			is Float -> saved.isFinite()
			is ScreenPosition -> saved.anchor != null && saved.x.isFinite() && saved.y.isFinite()
			else -> true
		}
	}

	private fun reportFailure(operation: String, failure: Exception) {
		System.err.println("[Artemis] Cannot $operation: $failure")
	}

	private inline fun <T> guarded(operation: String, block: () -> T): T? =
		try {
			block()
		} catch (failure: IOException) {
			reportFailure(operation, failure)
			null
		} catch (failure: RuntimeException) {
			reportFailure(operation, failure)
			null
		}
}
