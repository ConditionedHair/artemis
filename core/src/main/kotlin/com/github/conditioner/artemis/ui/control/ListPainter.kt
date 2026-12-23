package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Glyphs
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

private val wholePicture = Area(0, 0, 32, 32)
private val leftHalf = Area(0, 0, 16, 32)
private val rightHalf = Area(16, 0, 16, 32)
private val leftTop = Area(0, 0, 16, 16)
private val leftBottom = Area(0, 16, 16, 16)
private val rightTop = Area(16, 0, 16, 16)
private val rightBottom = Area(16, 16, 16, 16)

enum class RowArrow(internal val shape: GlyphShape, internal val clickArea: Area) {
	JOIN_WORLD(GlyphShape.PLAY, wholePicture),
	JOIN_SERVER(GlyphShape.PLAY, rightHalf),
	SERVER_UP(GlyphShape.UP, leftTop),
	SERVER_DOWN(GlyphShape.DOWN, leftBottom),
	PACK_ON(GlyphShape.CHEVRON, wholePicture),
	PACK_OFF(GlyphShape.BACK, leftHalf),
	PACK_UP(GlyphShape.UP, rightTop),
	PACK_DOWN(GlyphShape.DOWN, rightBottom),
}

object ListPainter {
	private const val ROW_RADIUS = 6.0
	private const val PLAY_GLYPH = 10.0
	private const val ARROW_GLYPH = 12.0
	private const val ARROW_DISC = 7.0
	private const val THUMB_WIDTH = 3.0
	private const val PING_WIDTH = 10.0
	private const val PING_HEIGHT = 8.0
	private const val PING_BARS = 5
	private const val PING_BAR = 1.2
	private const val PING_GAP = 1.0
	private const val PING_SHORTEST = 2.5
	private const val CROSS = 5.0
	private const val TAB_LINE = 0.5
	private const val PANEL_RADIUS = 5.0
	private const val COMPLETION_RADIUS = 3.0

	private val track = Color(0x15151b)
	private val thumb = Color(0x5a5770)
	private val arrowDisc = Color(Theme.surface.red, Theme.surface.green, Theme.surface.blue, 204)

	fun selection(renderer: GuiRenderer, row: Area, focused: Boolean) =
		renderer.surface(
			row.x, row.y, row.width, row.height, ROW_RADIUS, Theme.cardOn,
			if (focused) Theme.accent else Theme.cardOnBorder,
		)

	fun play(renderer: GuiRenderer, row: Area, hovered: Boolean) {
		val button = RowLayout.play(row)
		renderer.drawRoundedRectangle(
			button.x, button.y, button.width, button.height, Theme.CONTROL_RADIUS,
			if (hovered) accentHover else Theme.accent,
		)
		val inset = (button.width - PLAY_GLYPH) / 2
		Glyphs.draw(renderer, GlyphShape.PLAY, button.x + inset, button.y + inset, PLAY_GLYPH, Theme.accentInk)
	}

	fun arrow(renderer: GuiRenderer, pictureX: Double, pictureY: Double, arrow: RowArrow, hovered: Boolean) {
		val x = pictureX + arrow.clickArea.x + arrow.clickArea.width / 2
		val y = pictureY + arrow.clickArea.y + arrow.clickArea.height / 2
		renderer.drawDiscs(listOf(GuiRenderer.Disc(x, y, ARROW_DISC, arrowDisc)))
		Glyphs.draw(
			renderer, arrow.shape, x - ARROW_GLYPH / 2, y - ARROW_GLYPH / 2, ARROW_GLYPH,
			if (hovered) Theme.accent else Theme.text,
		)
	}

	fun scrollTrack(renderer: GuiRenderer, bar: Area) = scrollBar(renderer, bar, track)

	fun scrollThumb(renderer: GuiRenderer, bar: Area, dragging: Boolean) =
		scrollBar(renderer, bar, if (dragging) Theme.accent else thumb)

	private fun scrollBar(renderer: GuiRenderer, bar: Area, color: Color) =
		renderer.drawRoundedRectangle(
			bar.x + (bar.width - THUMB_WIDTH) / 2, bar.y, THUMB_WIDTH, bar.height, THUMB_WIDTH / 2, color,
		)

	fun ping(renderer: GuiRenderer, x: Double, y: Double, lit: Int, failed: Boolean) {
		repeat(PING_BARS) { bar ->
			val height = PING_SHORTEST + (PING_HEIGHT - PING_SHORTEST) * bar / (PING_BARS - 1)
			renderer.drawRectangle(
				x + bar * (PING_BAR + PING_GAP), y + PING_HEIGHT - height, PING_BAR, height,
				if (bar < lit && !failed) Theme.accent else Theme.disabled,
			)
		}
		if (!failed) return
		val left = x + (PING_WIDTH - CROSS) / 2
		val top = y + (PING_HEIGHT - CROSS) / 2
		Glyphs.line(renderer, left, top, left + CROSS, top + CROSS, 1.0, Theme.danger)
		Glyphs.line(renderer, left + CROSS, top, left, top + CROSS, 1.0, Theme.danger)
	}

	fun tabBar(renderer: GuiRenderer, area: Area) =
		renderer.drawRectangle(area.x, area.y, area.width, area.height, Theme.ink)

	fun tabLine(renderer: GuiRenderer, x: Double, bottom: Double, width: Double) =
		renderer.drawRectangle(x, bottom - TAB_LINE, width, TAB_LINE, Theme.line)

	fun panel(renderer: GuiRenderer, area: Area) =
		renderer.surface(area.x, area.y, area.width, area.height, PANEL_RADIUS, Theme.ink, Theme.cardOnBorder)

	fun usageLine(renderer: GuiRenderer, area: Area) =
		renderer.drawRectangle(area.x, area.y, area.width, area.height, Theme.ink)

	fun completionText(selected: Boolean): Color = if (selected) Theme.accent else Theme.text

	fun completionRow(renderer: GuiRenderer, area: Area) =
		renderer.drawRoundedRectangle(area.x, area.y, area.width, area.height, COMPLETION_RADIUS, Theme.cardOn)

	fun moreLine(renderer: GuiRenderer, area: Area) =
		renderer.drawRectangle(area.x, area.y, area.width, area.height, Theme.muted)
}
