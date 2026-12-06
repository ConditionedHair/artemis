package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.AttackDistanceTransformer
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

open class ReachDistanceHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
	private var reach = 0.0

	init {
		addTransformer(AttackDistanceTransformer())
		EventManager.register(this, this::onPlayerAttack)
	}

	override fun buildContent(group: ElementGroup) {
		HudElements.addBackground(this, group)
		HudElements.addCenteredValue(this, group, reach.toString(), "reach", "Reach: ", " blocks")
	}

	override val width: Double
		get() = HudElements.textWidth(HudElements.valueText(settings, reach.toString(), "Reach: ", " blocks"))

	override val height: Double
		get() = HudElements.textHeight()

	open fun onPlayerAttack(event: PlayerAttackEvent) {
		val attacker = event.attacker ?: return
		if (attacker == TargetDistanceAccess.clientPlayer) {
			val playerEyes =
				TargetDistanceAccess.getEntityPositionEyes(TargetDistanceAccess.clientPlayer)
			reach =
				Maths.round(
					TargetDistanceAccess.getDistance(TargetDistanceAccess.lookAt, playerEyes) *
						100.0
				) / 100.0
		}
	}

	override val displayName: String = "Reach Display"

	override val id: String = "ReachDisplay"

	override val supportedVersions: Array<String>
		get() = arrayOf("1.8.9")

	companion object {
		private val defaultSettings = createDefaultSettings()
		private val defaultSettingsSections = createSettingsSections()

		private fun createDefaultSettings(): Map<String, Any> =
			hashMapOf(
				"mode" to 0,
				"backgroundColor" to Color(0, 0, 0),
				"backgroundChroma" to false,
				"backgroundAlpha" to 128,
				"tagColor" to Color.WHITE,
				"tagChroma" to false,
				"tagAlpha" to 255,
				"reachColor" to Color.WHITE,
				"reachChroma" to false,
				"reachAlpha" to 255,
			)

		private fun createSettingsSections(): List<SettingsSection> =
			arrayListOf(
				SettingsGroup(8.0, ChoiceSettingControl("Mode", 20.0, "mode", "FPS: 60", "60 FPS")),
				SettingsGroup(
					8.0,
					ColorSettingControl(
						"Background Color",
						"backgroundColor",
						"backgroundAlpha",
						"backgroundChroma",
					),
					SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
					ColorSettingControl("Reach Tag Color", "tagColor", "tagAlpha", "tagChroma"),
					ColorSettingControl("Reach Color", "reachColor", "reachAlpha", "reachChroma"),
				),
			)
	}
}
