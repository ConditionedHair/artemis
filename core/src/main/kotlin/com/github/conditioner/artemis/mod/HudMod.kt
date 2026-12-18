package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.element.ElementGroup
import java.awt.Color

abstract class HudMod(
	defaultPosition: () -> ScreenPosition = {
		ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
	}
) : ConfigurableMod() {
	val position: Setting<ScreenPosition> = settings.custom("position", defaultPosition)
	val scale: Setting<Double> = settings.double("scale", 1.0)
	val background: ColorStyle = settings.colorStyle("background", Color.BLACK, alpha = 128)
	val backgroundRadius: Setting<Double> = settings.double("backgroundRadius", 4.0)

	val locked: Setting<Boolean> = settings.boolean("locked", false)

	var showPreview = false

	open val drawsLive: Boolean
		get() = false

	open fun beginRender() {}

	abstract fun buildContent(group: ElementGroup)

	abstract val width: Double

	abstract val height: Double

	open val realWidth: Double
		get() = width * ArtemisClient.platform.scaledWidth / 450.0

	open val realHeight: Double
		get() = height * ArtemisClient.platform.scaledWidth / 450.0
}
