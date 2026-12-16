package com.github.conditioner.artemis.mod.impl.resourcepack

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import java.awt.Color

/** EvergreenHUD's resource-pack card adapted to Artemis's native HUD and settings. */
class ResourcePackHud : HudMod(
	mapOf(
		"ignoreOverlay" to true,
		"backgroundColor" to Color.BLACK, "backgroundAlpha" to 128, "backgroundChroma" to false,
		"textColor" to Color.WHITE, "textAlpha" to 255, "textChroma" to false,
	),
	listOf(
		SettingsGroup(8.0, BooleanSettingControl("Ignore Overlay", "ignoreOverlay")),
		SettingsGroup(8.0,
			ColorSettingControl("Background Color", "backgroundColor", "backgroundAlpha", "backgroundChroma"),
			SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
			ColorSettingControl("Text Color", "textColor", "textAlpha", "textChroma"),
		),
	),
), ModDescriptor by Companion {
	private var current = ResourcePackInfo.DEFAULT

	init {
		EventManager.register<TickEvent>(this) {
			if (settings.getBoolean("enabled")) beginRender()
		}
	}
	private val pack get() = if (showPreview) ArtemisClient.platform.defaultResourcePack() else current
	private val font get() = ArtemisClient.platform.font
	private val lines get() = listOf(pack.title) + wrapPackDescription(pack.description, 140.0) { font.getStringWidth(it).toDouble() }

	override fun beginRender() {
		if (!showPreview) current = ArtemisClient.platform.resourcePack(settings.getBoolean("ignoreOverlay"))
	}

	override fun buildContent(group: ElementGroup) {
		HudElements.addBackground(this, group)
		val icon = pack.icon
		if (icon != null) {
			group.addChild(object : RectangleElement("icon", 4.0, 4.0, 32.0, 32.0, Color.WHITE) {
				override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
					ScreenController.renderer.drawImage(icon, left, top, 32.0 * xScale, 32.0 * yScale,
						0.0, 0.0, 1.0, 1.0, 1.0, 1.0)
				}
			})
		}
		for ((index, line) in lines.withIndex()) {
			group.addChild(MultiTextElement("line$index", 40.0, 4.0 + index * (font.fontHeight + 1.0), 1.0, 1.0, Color.WHITE,
				HudElements.text(settings, "text", line, 0.0, 0.0, "text")))
		}
	}

	override val width get() = 44.0 + lines.maxOf { font.getStringWidth(it).toDouble() }
	override val height get() = 8.0 + maxOf(32.0, lines.size * (font.fontHeight + 1.0) - 1.0)
	companion object : ModDescriptor {
		override val displayName = "Resource Pack"
		override val id = "ResourcePackDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
	}
}
