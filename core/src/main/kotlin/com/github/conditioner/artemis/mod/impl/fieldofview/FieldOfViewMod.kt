package com.github.conditioner.artemis.mod.impl.fieldofview

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Configurable sprint field of view. */
open class FieldOfViewMod : ConfigurableMod(), ModDescriptor by Companion {
	val customFov = settings.booleanAsInt("customizableFov", false)
	val sprintFov = settings.double("sprintFov", 1.1)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				BooleanSettingControl("Customizable FOV", customFov),
				ConditionalSettingControl(
					SliderSettingControl("Sprint FOV Change", sprintFov, 0.5, 1.5)
				) {
					customFov.value
				},
			)
		)

	private var previousFov = 0.0
	private var previousCheckTime = 0L

	init {
		instance = this
	}

	val usesCustomFov: Boolean
		get() = customFov.value && enabled.value

	/** Uses primitive observations so smoothing is independent of a native renderer. */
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
		override val displayName: String = "FOV Modifier"
		override val description get() = "Steady field of view while sprinting or using effects."
		override val id: String = "FOVModifier"
		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9")

		@get:JvmStatic
		var instance: FieldOfViewMod? = null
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
