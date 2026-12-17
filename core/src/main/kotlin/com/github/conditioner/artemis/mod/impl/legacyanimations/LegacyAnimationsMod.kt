package com.github.conditioner.artemis.mod.impl.legacyanimations

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Restores selected legacy first-person and armour animation effects. */
open class LegacyAnimationsMod : ConfigurableMod(), ModDescriptor by Companion {
	val oldBlockHit = settings.booleanAsInt("oldBlockHit", false)
	val redArmor = settings.booleanAsInt("redArmor", false)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				BooleanSettingControl("Old Block Hitting / Eating", oldBlockHit),
				BooleanSettingControl("Red Armor on Damage", redArmor),
			)
		)

	init {
		instance = this
	}

	val shouldCombineTextures: Boolean
		get() = redArmor.value && enabled.value

	/** The HUD swing intentionally depends on the option only, not the mod's enabled flag. */
	fun shouldSwingWhileUsing(
		hasHeldItem: Boolean,
		isUsingItem: Boolean,
		isAttacking: Boolean,
		isUsing: Boolean,
		targetsBlock: Boolean,
	): Boolean =
		oldBlockHit.value && hasHeldItem && isUsingItem &&
			isAttacking && isUsing && targetsBlock

	fun shouldRestartSwing(
		isSwingInProgress: Boolean,
		swingProgress: Int,
		hasteAmplifier: Int?,
		fatigueAmplifier: Int?,
	): Boolean {
		val duration = when {
			hasteAmplifier != null -> 6 - (1 + hasteAmplifier)
			fatigueAmplifier != null -> 6 + (1 + fatigueAmplifier) * 2
			else -> 6
		}
		return !isSwingInProgress || swingProgress >= duration / 2 || swingProgress < 0
	}

	/** Vanilla suppresses swing in these use-item transforms unless legacy block hitting is on. */
	fun applyFirstPersonTransform(
		renderer: FirstPersonItemRenderer,
		equipProgress: Float,
		swingProgress: Float,
	) {
		val swing =
			if (oldBlockHit.value && enabled.value)
				swingProgress
			else 0.0F
		renderer.transform(equipProgress, swing)
	}

	companion object : ModDescriptor {
		override val displayName: String = "Old Animations"
		override val description get() = "Classic block-hit and swing animations."
		override val category get() = ModCategory.VISUAL

		override val id: String = "OldAnimations"

		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9")

		@get:JvmStatic
		var instance: LegacyAnimationsMod? = null
			private set
	}
}
