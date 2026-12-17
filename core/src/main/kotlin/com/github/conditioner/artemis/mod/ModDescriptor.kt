package com.github.conditioner.artemis.mod

/** Metadata supplied by built-in mods, independent of their mutable settings. */
interface ModDescriptor {
	val displayName: String

	val id: String

	val supportedVersions: Array<String>

	/** One line for the module browser. */
	val description: String
		get() = ""

	/** Browser grouping; null means HUD for a [HudMod], otherwise Gameplay. */
	val category: ModCategory?
		get() = null
}

enum class ModCategory(val label: String) {
	HUD("HUD"),
	GAMEPLAY("Gameplay"),
	VISUAL("Visual"),
	PERFORMANCE("Performance"),
}

/** The descriptor's category, defaulting by mod type. */
val Mod.resolvedCategory: ModCategory
	get() = category ?: if (this is HudMod) ModCategory.HUD else ModCategory.GAMEPLAY
