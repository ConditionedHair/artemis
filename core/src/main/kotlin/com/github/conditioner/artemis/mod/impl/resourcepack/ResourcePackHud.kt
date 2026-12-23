package com.github.conditioner.artemis.mod.impl.resourcepack

import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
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
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class ResourcePackHud : HudMod(), ModDescriptor by Companion {
	val ignoreOverlay = settings.boolean("ignoreOverlay", true)
	val text = settings.colorStyle("text", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(BooleanSettingControl("Ignore Overlay", ignoreOverlay)),
			SettingsGroup(
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Text Color", text),
			),
		)

	private var current = ResourcePackInfo.DEFAULT

	init {
		EventManager.register<TickEvent> {
			if (enabled.value) beginRender()
		}
	}
	private val pack get() = if (showPreview) ArtemisClient.platform.defaultResourcePack() else current
	private val font get() = ArtemisClient.platform.font
	private val lines get() = listOf(pack.title) + wrapPackDescription(pack.description, 140.0) { font.stringWidth(it).toDouble() }

	override fun beginRender() {
		if (!showPreview) current = ArtemisClient.platform.resourcePack(ignoreOverlay.value)
	}

	override fun buildContent(group: ElementGroup) {
		HudElements.addBackground(this, group)
		val icon = pack.icon
		if (icon != null) {
			group.addChild(object : RectangleElement(4.0, 4.0, 32.0, 32.0, Color.WHITE) {
				override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
					ScreenController.renderer.drawImage(icon, left, top, 32.0 * xScale, 32.0 * yScale,
						0.0, 0.0, 1.0, 1.0, 1.0, 1.0)
				}
			})
		}
		for ((index, line) in lines.withIndex()) {
			group.addChild(MultiTextElement(40.0, 4.0 + index * (font.fontHeight + 1.0), 1.0, 1.0, Color.WHITE,
				HudElements.text(text, line, 0.0, 0.0)))
		}
	}

	override val width get() = 44.0 + lines.maxOf { font.stringWidth(it).toDouble() }
	override val height get() = 8.0 + maxOf(32.0, lines.size * (font.fontHeight + 1.0) - 1.0)
	companion object : ModDescriptor {
		override val id = "ResourcePackDisplay"
		override val displayName = "Resource Pack"
		override val description = "Name and icon of the active pack."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
