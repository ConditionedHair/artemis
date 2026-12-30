package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.platform.GameVersion

interface ModDescriptor {
	val id: String

	val previousIds: List<String>
		get() = emptyList()

	val displayName: String

	val supportedVersions: List<GameVersion>

	val description: String
		get() = ""

	val category: ModCategory?
		get() = null
}

enum class ModCategory(val label: String) {
	HUD("HUD"),
	GAMEPLAY("Gameplay"),
	VISUAL("Visual"),
}

val Mod.resolvedCategory: ModCategory
	get() = category ?: if (this is HudMod) ModCategory.HUD else ModCategory.GAMEPLAY
