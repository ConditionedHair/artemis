package com.github.conditioner.artemis.mod.impl.fovmodifier

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor

class FovModifierMod : ConfigurableMod(), ModDescriptor by Companion {
	val customFov = settings.booleanAsInt("customizableFov", false, "Customizable FOV")
	val sprintFov = settings.double("sprintFov", 1.1, "Sprint FOV Change", 0.5..1.5) { customFov.value }

	private var previousFov = 0.0
	private var previousCheckTime = 0L

	init {
		instance = this
	}

	val usesCustomFov: Boolean
		get() = customFov.value && enabled.value

	fun calculateFov(
		baseFov: Float,
		previousMultiplier: Float,
		currentMultiplier: Float,
		partialTicks: Float,
		sprinting: Boolean,
		currentTimeMillis: () -> Long = System::currentTimeMillis,
	): Float {
		if (!usesCustomFov) {
			return interpolateFov(baseFov, previousMultiplier, currentMultiplier, partialTicks)
		}
		val targetFov = baseFov * if (sprinting) sprintFov.value else 1.0
		val smoothedFov = previousFov +
			(targetFov - previousFov) / (80.0 * (currentTimeMillis() - previousCheckTime + 1L))
		previousCheckTime = currentTimeMillis()
		previousFov = smoothedFov
		return smoothedFov.toFloat()
	}

	companion object : ModDescriptor {
		override val id = "FOVModifier"
		override val displayName = "FOV Modifier"
		override val description = "Set how much sprinting changes your field of view."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)

		var instance: FovModifierMod? = null
			private set

		fun interpolateFov(
			baseFov: Float,
			previousMultiplier: Float,
			currentMultiplier: Float,
			partialTicks: Float,
		): Float = baseFov *
			(previousMultiplier + (currentMultiplier - previousMultiplier) * partialTicks)
	}
}
