package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** HUD sized uniformly against a 450-wide design space, with screen-relative positioning. */
abstract class HudMod(defaults: Map<String, Any?>, settingsSections: List<SettingsSection>) :
	ConfigurableMod(
		mapOf(
			"position" to ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT),
			"scale" to 1.0,
			"backgroundRadius" to 4.0,
		) + defaults,
		settingsSections,
	) {
	/** True while the position editor requests representative preview content. */
	var showPreview = false

	open fun beginRender() {}

	abstract fun buildContent(group: ElementGroup)

	abstract val width: Double

	abstract val height: Double

	open val realWidth: Double
		get() = width * ArtemisClient.platform.scaledWidth / 450.0

	open val realHeight: Double
		// Use the same factor as width: independent screen-height scaling stretches every
		// item, glyph and gap whenever the viewport is not exactly 16:9.
		get() = height * ArtemisClient.platform.scaledWidth / 450.0
}
