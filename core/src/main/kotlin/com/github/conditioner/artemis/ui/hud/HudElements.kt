package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.ChromaTextElement
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextContent
import com.github.conditioner.artemis.ui.element.text.TextElement
import java.awt.Color

/** Builds HUD backgrounds and styled text from the HUDs' existing setting keys. */
object HudElements {
	private const val CHROMA_CYCLE_MILLIS = 4000

	@JvmStatic
	fun addBackground(hud: HudMod, group: ElementGroup) {
		val settings = hud.settings
		val alpha = settings.getInt("backgroundAlpha")
		val background =
			if (settings.getBoolean("backgroundChroma")) {
				val position = settings.get("position", ScreenPosition::class.java)
				chroma(
					position.getAbsoluteX(hud),
					position.getAbsoluteY(hud),
					alpha,
					CHROMA_CYCLE_MILLIS,
				)
			} else {
				val colour = requireNotNull(settings.get("backgroundColor", Color::class.java)) {
					"backgroundColor"
				}
				withAlpha(colour, alpha)
			}
		val radius = settings.getDouble("backgroundRadius").coerceIn(0.0, minOf(hud.width, hud.height) / 2)
		group.addChild(
			if (radius == 0.0) RectangleElement("bg", 0.0, 0.0, hud.width, hud.height, background)
			else RoundedRectangleElement("bg", 0.0, 0.0, hud.width, hud.height, radius, background)
		)
	}

	/** Keeps element IDs separate from setting prefixes, e.g. armor's durability label. */
	@JvmStatic
	fun text(
		settings: ModSettings,
		id: String,
		text: String,
		x: Double,
		y: Double,
		style: String,
	): TextContent {
		val alpha = settings.getInt("${style}Alpha")
		if (settings.getBoolean("${style}Chroma")) {
			return ChromaTextElement(id, text, x, y, 1.0, 1.0, alpha, CHROMA_CYCLE_MILLIS)
		}
		return TextElement(
			id,
			text,
			x,
			y,
			1.0,
			1.0,
			withAlpha(settings.get("${style}Color", Color::class.java), alpha),
		)
	}

	/** Evergreen's TextHud uses four GUI pixels of padding on each edge. */
	const val TEXT_PADDING = 4.0

	fun textWidth(text: String): Double =
		ArtemisClient.platform.font.getStringWidth(text) + TEXT_PADDING * 2

	fun textHeight(lines: Int = 1): Double =
		ArtemisClient.platform.font.fontHeight * lines + (lines - 1) * 2.0 + TEXT_PADDING * 2

	fun valueText(settings: ModSettings, value: String, prefix: String, suffix: String): String =
		if (settings.getInt("mode") == 0) "$prefix$value" else "$value$suffix"

	/** Renders either "Tag: value" or "value unit", with independently styled segments. */
	@JvmStatic
	fun addCenteredValue(
		hud: HudMod,
		group: ElementGroup,
		value: String,
		valueStyle: String,
		prefix: String,
		suffix: String,
	) {
		val settings = hud.settings
		val tagFirst = settings.getInt("mode") == 0
		val tag = if (tagFirst) prefix else suffix
		val fullText = if (tagFirst) "$tag$value" else "$value$tag"
		val x = hud.width / 2.0 - ArtemisClient.platform.font.getStringWidth(fullText) / 2.0
		val y = hud.height / 2.0 - ArtemisClient.platform.font.fontHeight / 2.0
		val tagElement = text(settings, "tag", tag, x, y, "tag")
		val valueElement = text(settings, valueStyle, value, x, y, valueStyle)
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
