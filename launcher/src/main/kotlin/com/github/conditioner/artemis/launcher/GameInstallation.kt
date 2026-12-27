package com.github.conditioner.artemis.launcher

import com.github.conditioner.artemis.platform.GameVersion
import java.nio.file.Path

enum class GameInstallation(val gameVersion: GameVersion, private val directory: String) {
	LEGACY(GameVersion.ONE_EIGHT_NINE, ".cache/client"),
	MODERN(GameVersion.ONE_TWENTY_ONE_TEN, ".cache/vanilla12110/dev-game");

	val version: String = gameVersion.versionString
	val runTask: String = ":versions:$version:runClient"

	fun settingsDirectory(root: Path): Path = root.resolve(directory).resolve("Artemis/settings")

	companion object {
		fun find(version: String?): GameInstallation? = entries.firstOrNull { it.version == version }
	}
}
