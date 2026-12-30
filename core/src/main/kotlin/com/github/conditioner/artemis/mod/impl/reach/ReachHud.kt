package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color
import kotlin.math.roundToInt

class ReachHud : HudMod({ ScreenPosition(0.15, 0.111, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.AFTER, "Mode", listOf(TagPosition.BEFORE, TagPosition.AFTER), { label.example(it, "3.0") })

	init {
		settings.group()
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val tag = settings.colorStyle("tag", colorScheme.silver, "Reach Tag Color")
	val reachStyle = settings.colorStyle("reach", colorScheme.white, "Reach Color")

	override val look get() = super.look + mode

	private var reach = 0.0

	private val display: String
		get() = (if (showPreview && reach == 0.0) PREVIEW_REACH else reach).toString()

	init {
		EventManager.register(this::onPlayerAttack)
	}

	override fun Canvas.render() {
		drawBackground()
		drawTagged(label, mode.value, display, tag, reachStyle)
	}

	override val width: Double
		get() = HudElements.textWidth(label.join(mode.value, display))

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
		private const val PREVIEW_REACH = 2.94
		private val label = HudTag("Reach ", " blocks")

		override val id = "Reach"
		override val previousIds = listOf("ReachDisplay")
		override val displayName = "Reach"
		override val description = "Distance of your last hit."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
