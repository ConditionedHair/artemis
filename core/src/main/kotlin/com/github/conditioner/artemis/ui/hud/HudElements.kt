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

/** Builds HUD backgrounds and styled text from the HUDs' typed style settings. */
object HudElements {
	private const val CHROMA_CYCLE_MILLIS = ColorStyle.CHROMA_CYCLE_MILLIS

	@JvmStatic
	fun addBackground(hud: HudMod, group: ElementGroup) {
		val position = hud.position.value
		val background = hud.background.resolve(position.getAbsoluteX(hud), position.getAbsoluteY(hud))
		val radius = hud.backgroundRadius.value.coerceIn(0.0, minOf(hud.width, hud.height) / 2)
		group.addChild(
			if (radius == 0.0) RectangleElement("bg", 0.0, 0.0, hud.width, hud.height, background)
			else RoundedRectangleElement("bg", 0.0, 0.0, hud.width, hud.height, radius, background)
		)
	}

	/** Text drawn in [style]; chroma text cycles per glyph rather than by HUD position. */
	@JvmStatic
	fun text(style: ColorStyle, id: String, text: String, x: Double, y: Double): TextContent {
		val alpha = style.alpha.value
		if (style.chroma.value) {
			return ChromaTextElement(id, text, x, y, 1.0, 1.0, alpha, CHROMA_CYCLE_MILLIS)
		}
		return TextElement(id, text, x, y, 1.0, 1.0, withAlpha(style.color.value, alpha))
	}

	/** Evergreen's TextHud uses four GUI pixels of padding on each edge. */
	const val TEXT_PADDING = 4.0

	fun textWidth(text: String): Double =
		ArtemisClient.platform.font.getStringWidth(text) + TEXT_PADDING * 2

	fun textHeight(lines: Int = 1): Double =
		ArtemisClient.platform.font.fontHeight * lines + (lines - 1) * 2.0 + TEXT_PADDING * 2

	fun valueText(tagFirst: Boolean, value: String, prefix: String, suffix: String): String =
		if (tagFirst) "$prefix$value" else "$value$suffix"

	/** Renders either "Tag: value" or "value unit", with independently styled segments. */
	@JvmStatic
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
		val x = hud.width / 2.0 - ArtemisClient.platform.font.getStringWidth(fullText) / 2.0
		val y = hud.height / 2.0 - ArtemisClient.platform.font.fontHeight / 2.0
		val tagElement = text(tagStyle, "tag", tag, x, y)
		val valueElement = text(valueStyle, valueStyle.prefix, value, x, y)
		group.addChild(
			MultiTextElement(
				"text",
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

	@JvmStatic
	fun withAlpha(color: Color, alpha: Int): Color =
		Color(color.red, color.green, color.blue, alpha)

	@JvmStatic
	fun chroma(x: Double, y: Double, alpha: Int, cycleMillis: Int): Color {
		val phaseMillis = (System.currentTimeMillis() - (x * 10.0 - y * 10.0)).toLong()
		val rainbow =
			Color(Color.HSBtoRGB((phaseMillis % cycleMillis).toFloat() / cycleMillis, 0.8f, 0.8f))
		return withAlpha(rainbow, alpha)
	}
}
