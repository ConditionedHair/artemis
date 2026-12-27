package com.github.conditioner.artemis.launcher

import com.google.gson.Gson
import com.google.gson.JsonParseException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

data class Preferences(val version: String = GameInstallation.entries.first().version, val reduceMotion: Boolean = false)

class PreferencesStore(private val file: Path) {
	private val gson = Gson()

	fun load(): Preferences {
		val saved =
			try {
				if (Files.exists(file)) gson.fromJson(Files.readString(file), Preferences::class.java) else null
			} catch (_: IOException) {
				null
			} catch (_: JsonParseException) {
				null
			}
		return saved?.takeIf { GameInstallation.find(it.version) != null } ?: Preferences()
	}

	fun save(preferences: Preferences) = replaceFile(file, gson.toJson(preferences))
}
