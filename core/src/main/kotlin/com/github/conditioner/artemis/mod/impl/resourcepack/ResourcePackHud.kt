package com.github.conditioner.artemis.mod.impl.resourcepack

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.ui.render.wrapFormatted
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class ResourcePackHud : MeasuredHud(), ModDescriptor by Companion {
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

	override fun beginRender() {
		if (!showPreview) current = ArtemisClient.platform.resourcePack(ignoreOverlay.value)
	}

	override fun measure(): HudLayout {
		val pack = if (showPreview) ArtemisClient.platform.defaultResourcePack() else current
		val font = ArtemisClient.platform.font
		fun measureText(line: String) = font.stringWidth(line).toDouble()
		val lines = listOf(pack.title) + wrapFormatted(pack.description, 140.0, ::measureText)
		val lineHeight = font.fontHeight + 1.0
		return HudLayout(44.0 + lines.maxOf(::measureText), 8.0 + maxOf(32.0, lines.size * lineHeight - 1.0)) {
			drawBackground()
			pack.icon?.let { image(it, 4.0, 4.0, 32.0, 32.0) }
			for ((index, line) in lines.withIndex()) text(line, 40.0, 4.0 + index * lineHeight, text)
		}
	}

	companion object : ModDescriptor {
		override val id = "ResourcePackDisplay"
		override val displayName = "Resource Pack"
		override val description = "Name and icon of the active pack."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
