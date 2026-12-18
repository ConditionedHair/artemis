package com.github.conditioner.artemis.mod

interface ModDescriptor {
	val displayName: String

	val id: String

	val supportedVersions: Array<String>

	val description: String
		get() = ""

	val category: ModCategory?
		get() = null
}

enum class ModCategory(val label: String) {
	HUD("HUD"),
	GAMEPLAY("Gameplay"),
	VISUAL("Visual"),
	PERFORMANCE("Performance"),
}

val Mod.resolvedCategory: ModCategory
	get() = category ?: if (this is HudMod) ModCategory.HUD else ModCategory.GAMEPLAY
