package com.github.conditioner.artemis.mod.impl.waveycapes

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import java.util.WeakHashMap

class WaveyCapesMod : ConfigurableMod(), ModDescriptor by Companion {
	private val simulations = WeakHashMap<Any, CapeSimulation>()

	init {
		settings.group("Cape")
	}

	private val weight = settings.double("weight", 1.0, "Weight", MIN_WEIGHT..MAX_WEIGHT)
	private val wind = settings.boolean("wind", true, "Wind")

	init {
		settings.group("Visibility")
	}

	private val others = settings.boolean("others", true, "Show on Others")
	private val distance = settings.int("distance", DEFAULT_DISTANCE, "Distance", MIN_DISTANCE..MAX_DISTANCE)

	init {
		instance = this
	}

	private fun shows(self: Boolean, distanceSquared: Double): Boolean {
		val limit = distance.value.coerceIn(MIN_DISTANCE, MAX_DISTANCE)
		return (self || others.value) && distanceSquared <= limit * limit
	}

	private fun simulate(player: Any, tick: Int, partialTicks: Float, motion: () -> CapeMotion): CapeShape {
		val simulation = simulations.getOrPut(player, ::CapeSimulation)
		simulation.advance(tick, weight.value.coerceIn(MIN_WEIGHT, MAX_WEIGHT).toFloat(), wind.value, motion)
		return CapeShape(simulation.points(partialTicks))
	}

	companion object : ModDescriptor {
		override val id = "WaveyCapes"
		override val displayName = "Wavey Capes"
		override val description = "Capes bend and sway as players move."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private const val MIN_WEIGHT = 0.5
		private const val MAX_WEIGHT = 2.0
		private const val MIN_DISTANCE = 8
		private const val MAX_DISTANCE = 64
		private const val DEFAULT_DISTANCE = 32

		private var instance: WaveyCapesMod? = null

		fun shape(
			player: Any,
			self: Boolean,
			distanceSquared: Double,
			tick: Int,
			partialTicks: Float,
			motion: () -> CapeMotion,
		): CapeShape? =
			instance
				?.takeIf { it.enabled.value && it.shows(self, distanceSquared) }
				?.simulate(player, tick, partialTicks, motion)
	}
}
