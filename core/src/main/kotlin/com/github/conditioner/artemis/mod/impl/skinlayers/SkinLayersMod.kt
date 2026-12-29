package com.github.conditioner.artemis.mod.impl.skinlayers

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion

class SkinLayersMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Layers")
	}

	private val hat = settings.boolean("hat", true, "Hat")
	private val jacket = settings.boolean("jacket", true, "Jacket")
	private val sleeves = settings.boolean("sleeves", true, "Sleeves")
	private val trousers = settings.boolean("trousers", true, "Trousers")
	private val playerHeads = settings.boolean("playerHeads", true, "Player Heads")

	init {
		settings.group("Visibility")
	}

	private val others = settings.boolean("others", true, "Show on Others")
	private val distance = settings.int("distance", DEFAULT_DISTANCE, "Distance", MIN_DISTANCE..MAX_DISTANCE)

	init {
		instance = this
	}

	private fun near(distanceSquared: Double): Boolean {
		val limit = distance.value.coerceIn(MIN_DISTANCE, MAX_DISTANCE)
		return distanceSquared <= limit * limit
	}

	private fun shows(box: SkinBox): Boolean =
		when (box) {
			SkinBox.HAT -> hat.value
			SkinBox.HEAD -> playerHeads.value
			SkinBox.JACKET -> jacket.value
			SkinBox.LEFT_SLEEVE,
			SkinBox.RIGHT_SLEEVE,
			SkinBox.SLIM_LEFT_SLEEVE,
			SkinBox.SLIM_RIGHT_SLEEVE,
			-> sleeves.value
			SkinBox.LEFT_TROUSERS,
			SkinBox.RIGHT_TROUSERS,
			-> trousers.value
		}

	companion object : ModDescriptor {
		override val id = "SkinLayers"
		override val displayName = "3D Skin Layers"
		override val description = "Raise the outer layer of player skins."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private const val MIN_DISTANCE = 8
		private const val MAX_DISTANCE = 64
		private const val DEFAULT_DISTANCE = 24

		private var instance: SkinLayersMod? = null

		private val active: SkinLayersMod?
			get() = instance?.takeIf { it.enabled.value }

		fun playerShown(self: Boolean, distanceSquared: Double): Boolean =
			active?.let { (self || it.others.value) && it.near(distanceSquared) } == true

		fun headShown(distanceSquared: Double): Boolean = active?.near(distanceSquared) == true

		fun partShown(box: SkinBox): Boolean = active?.shows(box) == true
	}
}
