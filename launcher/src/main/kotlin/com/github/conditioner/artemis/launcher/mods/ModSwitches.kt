package com.github.conditioner.artemis.launcher.mods

import com.github.conditioner.artemis.launcher.GameInstallation
import com.github.conditioner.artemis.launcher.replaceFile
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ModRegistry
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

data class ModSummary(
	val id: String,
	val name: String,
	val description: String,
	val category: String,
	val versions: List<String>,
)

class ModSwitches(private val root: Path) {
	private val gson = GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create()
	private val descriptors = ModRegistry.descriptors.sortedBy { it.displayName.lowercase() }

	val catalogue: List<ModSummary> =
		descriptors.map { mod ->
			ModSummary(
				mod.id,
				mod.displayName,
				mod.description,
				categoryOf(mod).label,
				mod.supportedVersions.map { it.versionString },
			)
		}

	fun enabled(): Map<String, List<String>> =
		GameInstallation.entries.associate { game ->
			game.version to descriptors.filter { game.gameVersion in it.supportedVersions && isEnabled(game, it) }.map { it.id }
		}

	fun set(game: GameInstallation, id: String, enabled: Boolean) {
		val mod = requireNotNull(descriptors.find { it.id == id && game.gameVersion in it.supportedVersions }) {
			"$id is not available on ${game.version}"
		}
		val file = settingsFile(game, mod)
		val settings = if (Files.exists(file)) read(file) else JsonObject().apply { addProperty("@type", "HashMap") }
		settings.addProperty(ENABLED, enabled)
		replaceFile(file, gson.toJson(settings))
	}

	private fun isEnabled(game: GameInstallation, mod: ModDescriptor): Boolean {
		val file = settingsFile(game, mod)
		if (!Files.exists(file)) return false
		return try {
			read(file).get(ENABLED)?.takeIf { it.isJsonPrimitive }?.asBoolean == true
		} catch (_: IOException) {
			false
		}
	}

	private fun read(file: Path): JsonObject =
		try {
			JsonParser.parseString(Files.readString(file)).asJsonObject
		} catch (failure: JsonParseException) {
			throw IOException("Cannot read ${file.fileName}", failure)
		} catch (failure: IllegalStateException) {
			throw IOException("Cannot read ${file.fileName}", failure)
		}

	private fun settingsFile(game: GameInstallation, mod: ModDescriptor): Path =
		game.settingsDirectory(root).resolve("${mod.id}.config")

	private fun categoryOf(mod: ModDescriptor): ModCategory {
		val isHud = mod.javaClass.enclosingClass?.let(HudMod::class.java::isAssignableFrom) == true
		return mod.category ?: if (isHud) ModCategory.HUD else ModCategory.GAMEPLAY
	}

	private companion object {
		const val ENABLED = "enabled"
	}
}
