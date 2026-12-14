package com.github.conditioner.artemis.ui.chrome

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme

/** Painting only. Native sliders retain their ranges, snapping and mouse-coordinate mapping. */
object NativeSliderTheme {
	private data class SliderGeometry(val start: Double, val end: Double, val thumb: Double, val trackY: Double)

	private fun geometry(x: Int, y: Int, width: Int, height: Int, position: Double, trackInset: Double): SliderGeometry {
		val inset = trackInset.coerceIn(0.0, width / 2.0)
		val start = x + inset
		val end = x + width - inset
		val fraction = if (position.isFinite()) position.coerceIn(0.0, 1.0) else 0.0
		return SliderGeometry(start, end, start + (end - start) * fraction, y + height - 3.5)
	}

	fun drawSlider(renderer: GuiRenderer, text: String, x: Int, y: Int, width: Int, height: Int, enabled: Boolean, hovered: Boolean, position: Double, trackInset: Double) {
		if (width <= 0 || height <= 0) return
		val colors = NativeButtonTheme.colors(enabled, hovered)
		val radius = minOf(Theme.CONTROL_RADIUS, height / 2.0, width / 2.0)
		renderer.drawRoundedRectangle(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), radius, colors.border)
		renderer.drawRoundedRectangle(x + 0.75, y + 0.75, (width - 1.5).coerceAtLeast(0.0), (height - 1.5).coerceAtLeast(0.0), (radius - 0.75).coerceAtLeast(0.0), colors.surface)
		val geometry = geometry(x, y, width, height, position, trackInset)
		val trackHeight = minOf(2.0, height / 4.0)
		val thumbWidth = minOf(4.0, width.toDouble())
		val thumbHeight = minOf(5.0, height.toDouble())
		val accent = if (enabled) Theme.accent else Theme.muted
		renderer.drawRoundedRectangle(geometry.start, geometry.trackY - trackHeight / 2, geometry.end - geometry.start, trackHeight, trackHeight / 2, Theme.border)
		renderer.drawRoundedRectangle(geometry.start, geometry.trackY - trackHeight / 2, geometry.thumb - geometry.start, trackHeight, trackHeight / 2, accent)
		renderer.drawRoundedRectangle(geometry.thumb - thumbWidth / 2, geometry.trackY - thumbHeight / 2, thumbWidth, thumbHeight, thumbWidth / 2, accent)
		val textWidth = renderer.getStringWidth(text)
		val captionHeight = (height - 7.0).coerceAtLeast(0.0)
		val scale = minOf(1.0, (width - 8.0).coerceAtLeast(0.0) / textWidth.coerceAtLeast(1), captionHeight / renderer.fontHeight)
		renderer.drawString(text, x + (width - textWidth * scale) / 2, y + 1 + (captionHeight - renderer.fontHeight * scale) / 2, scale, scale, colors.text)
	}
}
