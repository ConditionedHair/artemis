package com.github.conditioner.artemis.mod.impl.fieldofview

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Configurable sprint field of view; setting keys remain stable for persistence. */
open class FieldOfViewMod :
	ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor by Companion {
	private var previousFov = 0.0
	private var previousCheckTime = 0L

	init {
		instance = this
	}

	val usesCustomFov: Boolean
		get() = settings.getInt("customizableFov") == 1 && settings.getBoolean("enabled")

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
		val targetFov = baseFov * if (sprinting) settings.getDouble("sprintFov") else 1.0
		val smoothedFov = previousFov +
			(targetFov - previousFov) / (80.0 * (currentTimeMillis() - previousCheckTime + 1L))
		previousCheckTime = currentTimeMillis()
		previousFov = smoothedFov
		return smoothedFov.toFloat()
	}

	companion object : ModDescriptor {
		override val displayName: String = "FOV Modifier"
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

		private fun createDefaultSettings(): Map<String, Any> =
			hashMapOf("customizableFov" to 0, "sprintFov" to 1.1)

		private fun createSettingsSections(): List<SettingsSection> =
			listOf(
				SettingsGroup(
					8.0,
					BooleanSettingControl("Customizable FOV", "customizableFov"),
					ConditionalSettingControl(
						SliderSettingControl("Sprint FOV Change", "sprintFov", 0.5, 1.5),
						"customizableFov",
						1,
					),
				)
			)
	}
}
