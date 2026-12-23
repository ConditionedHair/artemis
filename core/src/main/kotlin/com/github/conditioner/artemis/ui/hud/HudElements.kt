package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.ChromaTextElement
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextContent
import com.github.conditioner.artemis.ui.element.text.TextElement
import java.awt.Color

object HudElements {
	private const val CHROMA_CYCLE_MILLIS = ColorStyle.CHROMA_CYCLE_MILLIS

	fun addBackground(hud: HudMod, group: ElementGroup) {
		val position = hud.position.value
		val background = hud.background.resolve(position.absoluteX(hud), position.absoluteY(hud))
		val radius = hud.backgroundRadius.value.coerceIn(0.0, minOf(hud.width, hud.height) / 2)
		group.addChild(
			if (radius == 0.0) RectangleElement(0.0, 0.0, hud.width, hud.height, background)
			else RoundedRectangleElement(0.0, 0.0, hud.width, hud.height, radius, background)
		)
	}

	fun text(style: ColorStyle, text: String, x: Double, y: Double): TextContent {
		val alpha = style.alpha.value
		if (style.chroma.value) {
			return ChromaTextElement(text, x, y, 1.0, 1.0, alpha, CHROMA_CYCLE_MILLIS)
		}
		return TextElement(text, x, y, 1.0, 1.0, withAlpha(style.color.value, alpha))
	}

	const val TEXT_PADDING = 4.0

	fun textWidth(text: String): Double =
		ArtemisClient.platform.font.stringWidth(text) + TEXT_PADDING * 2

	fun textHeight(lines: Int = 1): Double =
		ArtemisClient.platform.font.fontHeight * lines + (lines - 1) * 2.0 + TEXT_PADDING * 2

	fun valueText(tagFirst: Boolean, value: String, prefix: String, suffix: String): String =
		if (tagFirst) "$prefix$value" else "$value$suffix"

	fun addCenteredValue(
		hud: HudMod,
		group: ElementGroup,
		value: String,
		tagFirst: Boolean,
		tagStyle: ColorStyle,
		valueStyle: ColorStyle,
		prefix: String,
		suffix: String,
	) {
		val tag = if (tagFirst) prefix else suffix
		val fullText = if (tagFirst) "$tag$value" else "$value$tag"
		val x = hud.width / 2.0 - ArtemisClient.platform.font.stringWidth(fullText) / 2.0
		val y = hud.height / 2.0 - ArtemisClient.platform.font.fontHeight / 2.0
		val tagElement = text(tagStyle, tag, x, y)
		val valueElement = text(valueStyle, value, x, y)
		group.addChild(
			MultiTextElement(
				0.0,
				0.0,
				1.0,
				1.0,
				Color.WHITE,
				if (tagFirst) tagElement else valueElement,
				if (tagFirst) valueElement else tagElement,
			)
		)
	}

	fun withAlpha(color: Color, alpha: Int): Color =
		Color(color.red, color.green, color.blue, alpha)

	fun chroma(x: Double, y: Double, alpha: Int, cycleMillis: Int): Color {
		val phaseMillis = (System.currentTimeMillis() - (x * 10.0 - y * 10.0)).toLong()
		val rainbow =
			Color(Color.HSBtoRGB((phaseMillis % cycleMillis).toFloat() / cycleMillis, 0.8f, 0.8f))
		return withAlpha(rainbow, alpha)
	}
}
