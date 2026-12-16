package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.element.ElementGroup
import java.awt.Color

/** HUD sized uniformly against a 450-wide design space, with screen-relative positioning. */
abstract class HudMod(
	defaultPosition: () -> ScreenPosition = {
		ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
	}
) : ConfigurableMod() {
	val position: Setting<ScreenPosition> = settings.custom("position", defaultPosition)
	val scale: Setting<Double> = settings.double("scale", 1.0)
	val background: ColorStyle = settings.colorStyle("background", Color.BLACK, alpha = 128)
	val backgroundRadius: Setting<Double> = settings.double("backgroundRadius", 4.0)

	/** Pins position and scale in the HUD editor; screen-fit clamping still applies. */
	val locked: Setting<Boolean> = settings.boolean("locked", false)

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
