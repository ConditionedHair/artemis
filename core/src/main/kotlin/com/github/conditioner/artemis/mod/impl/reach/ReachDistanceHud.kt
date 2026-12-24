package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

class ReachDistanceHud : HudMod(), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.BEFORE, listOf(TagPosition.BEFORE, TagPosition.AFTER)) {
			if (it == TagPosition.BEFORE) "Reach: 3.0" else "3.0 blocks"
		}
	val tag = settings.colorStyle("tag", Color.WHITE)
	val reachStyle = settings.colorStyle("reach", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(ChoiceSettingControl("Mode", mode)),
			SettingsGroup(
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Reach Tag Color", tag),
				ColorSettingControl("Reach Color", reachStyle),
			),
		)

	private val tagFirst get() = mode.value == TagPosition.BEFORE

	private var reach = 0.0

	init {
		EventManager.register(this::onPlayerAttack)
	}

	override fun buildContent(group: ElementGroup) {
		HudElements.addBackground(this, group)
		HudElements.addCenteredValue(
			this, group, reach.toString(), tagFirst, tag, reachStyle, "Reach: ", " blocks",
		)
	}

	override val width: Double
		get() = HudElements.textWidth(HudElements.valueText(tagFirst, reach.toString(), "Reach: ", " blocks"))

	override val height: Double
		get() = HudElements.textHeight()

	fun onPlayerAttack(event: PlayerAttackEvent) {
		val attacker = event.attacker ?: return
		val observations = ArtemisClient.platform.observations
		if (attacker !== observations.clientPlayer) return
		val distance = observations.targetDistance ?: return
		reach = Maths.round(distance * 100.0) / 100.0
	}

	companion object : ModDescriptor {
		override val id = "ReachDisplay"
		override val displayName = "Reach Display"
		override val description = "Distance of your last hit."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
