package com.github.conditioner.artemis.ui.chrome

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

/** Pure native-button visual state. Disabled always wins over hover. */
object NativeButtonTheme {
	data class Colors(val surface: Color, val border: Color, val text: Color)

	fun colors(enabled: Boolean, hovered: Boolean) =
		when {
			!enabled -> Colors(Theme.disabled, Theme.border, Theme.muted)
			hovered -> Colors(Theme.hover, Theme.accent, Theme.text)
			else -> Colors(Theme.control, Theme.border, Theme.text)
		}

	fun draw(renderer: GuiRenderer, text: String, x: Int, y: Int, width: Int, height: Int, enabled: Boolean, hovered: Boolean) {
		if (width <= 0 || height <= 0) return
		val colors = colors(enabled, hovered)
		val radius = minOf(Theme.CONTROL_RADIUS, height / 2.0, width / 2.0)
		renderer.drawRoundedRectangle(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), radius, colors.border)
		renderer.drawRoundedRectangle(x + 0.75, y + 0.75, (width - 1.5).coerceAtLeast(0.0), (height - 1.5).coerceAtLeast(0.0), (radius - 0.75).coerceAtLeast(0.0), colors.surface)
		val textWidth = renderer.getStringWidth(text)
		val scale = minOf(1.0, (width - 8.0).coerceAtLeast(0.0) / textWidth.coerceAtLeast(1), (height - 4.0).coerceAtLeast(0.0) / renderer.fontHeight)
		renderer.drawString(text, x + (width - textWidth * scale) / 2, y + (height - renderer.fontHeight * scale) / 2, scale, scale, colors.text)
	}
}
