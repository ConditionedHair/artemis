package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import java.awt.Color
import kotlin.math.roundToInt

class ReachHud : HudMod(), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.BEFORE, "Mode", listOf(TagPosition.BEFORE, TagPosition.AFTER), { label.example(it, "3.0") })

	init {
		settings.group()
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val tag = settings.colorStyle("tag", Color.WHITE, "Reach Tag Color")
	val reachStyle = settings.colorStyle("reach", Color.WHITE, "Reach Color")

	private var reach = 0.0

	init {
		EventManager.register(this::onPlayerAttack)
	}

	override fun Canvas.render() {
		drawBackground()
		drawTagged(label, mode.value, reach.toString(), tag, reachStyle)
	}

	override val width: Double
		get() = HudElements.textWidth(label.join(mode.value, reach.toString()))

	override val height: Double
		get() = HudElements.textHeight()

	fun onPlayerAttack(event: PlayerAttackEvent) {
		val attacker = event.attacker ?: return
		val observations = ArtemisClient.platform.observations
		if (attacker !== observations.clientPlayer) return
		val distance = observations.targetDistance ?: return
		reach = (distance * 100.0).roundToInt() / 100.0
	}

	companion object : ModDescriptor {
		private val label = HudTag("Reach: ", " blocks")

		override val id = "Reach"
		override val previousIds = listOf("ReachDisplay")
		override val displayName = "Reach"
		override val description = "Distance of your last hit."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
