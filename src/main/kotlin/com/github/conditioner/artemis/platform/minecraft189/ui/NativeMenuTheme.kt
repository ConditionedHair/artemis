package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import kotlin.math.floor

/** Integer geometry is shared by native painting and Minecraft's unmodified hit tests. */
internal object NativeMenuLayout {
	const val BRAND_HEIGHT = 84.0
	// Native warnings remain two unscaled 12px lines, with a 2px backdrop and breathing room.
	private const val WARNING_HEIGHT = 32.0

	data class Placement(val index: Int, val x: Int, val y: Int, val width: Int, val height: Int)
	data class Layout(val center: Double, val top: Double, val scale: Double, val buttons: List<Placement>, val primaryCount: Int)

	fun arrange(width: Int, height: Int, ids: List<Int>): Layout {
		val utility = ids.indices.filter { ids[it] in listOf(0, 5, 4) }.sortedBy { listOf(0, 5, 4).indexOf(ids[it]) }
		val primary = ids.indices.filterNot { it in utility }
		val extraRows = (primary.size - 3).coerceAtLeast(0) * 44.0
		val scalableHeight = 320.0 + extraRows
		val margin = minOf(20.0, height * 0.05)
		val scale = minOf(1.0, (width - minOf(24.0, width * 0.06)) / 600, (height - margin - WARNING_HEIGHT) / scalableHeight).coerceAtLeast(0.01)
		val center = width / 2.0
		val top = (height - scalableHeight * scale - WARNING_HEIGHT) / 2
		fun placement(index: Int, x: Double, y: Double, w: Double, h: Double = 36.0) =
			Placement(index, floor(center + (x - 300) * scale).toInt(), floor(top + y * scale + WARNING_HEIGHT).toInt(), (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
		val buttons = primary.mapIndexed { row, index -> placement(index, 332.0, 90.0 + row * 44, 236.0) } +
			utility.mapIndexed { column, index ->
				placement(index, 580.0 - (utility.size - column) * 44, 266.0 + extraRows, 32.0, 32.0)
			}
		return Layout(center, top, scale, buttons, primary.size)
	}
}

/** Pure native-button visual state. Disabled always wins over hover. */
internal object NativeButtonTheme {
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
		val radius = minOf(Theme.controlRadius, height / 2.0, width / 2.0)
		renderer.drawRoundedRectangle(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble(), radius, colors.border)
		renderer.drawRoundedRectangle(x + 0.75, y + 0.75, (width - 1.5).coerceAtLeast(0.0), (height - 1.5).coerceAtLeast(0.0), (radius - 0.75).coerceAtLeast(0.0), colors.surface)
		val textWidth = renderer.getStringWidth(text)
		val scale = minOf(1.0, (width - 8.0).coerceAtLeast(0.0) / textWidth.coerceAtLeast(1), (height - 4.0).coerceAtLeast(0.0) / renderer.fontHeight)
		renderer.drawString(text, x + (width - textWidth * scale) / 2, y + (height - renderer.fontHeight * scale) / 2, scale, scale, colors.text)
	}
}
