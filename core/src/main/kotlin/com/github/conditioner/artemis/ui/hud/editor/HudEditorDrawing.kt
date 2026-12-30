package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha
import java.awt.Color
import kotlin.math.roundToInt

private const val ICON_RESOURCE = "hud-editor-actions.png"
private const val CHIP_TEXT_SCALE = 0.8
private const val CHIP_PADDING = 5.0
private const val LOCK_BADGE_SIZE = 7.0
private const val HANDLE_SIZE = 3.5
private const val DASH = 2.0
private const val DASH_STEP = 3.5
private const val FAINT = 90
private const val KEYLINE = 0.5
private val GRID_MINOR = Color(255, 255, 255, 14)
private val GRID_MAJOR = Color(255, 255, 255, 30)

internal enum class EditorIcon { SETTINGS, REMOVE, UNLOCKED, LOCKED }

internal class OutlineState(
	val selected: Boolean,
	val drag: HudDrag?,
	val pointerX: Double,
	val pointerY: Double,
)

internal fun Canvas.editorIcon(icon: EditorIcon, x: Double, y: Double, size: Double) =
	image(
		ICON_RESOURCE,
		x,
		y,
		size,
		size,
		icon.ordinal * UiIcon.CELL_SIZE,
		0.0,
		UiIcon.CELL_SIZE,
		UiIcon.CELL_SIZE,
		EditorIcon.entries.size * UiIcon.CELL_SIZE,
		UiIcon.CELL_SIZE,
	)

internal fun Canvas.drawGrid() {
	val width = platform.scaledWidth
	val height = platform.scaledHeight
	val step = HudSnapping.GRID_STEP
	fun color(index: Int) = if (index % 4 == 0) GRID_MAJOR else GRID_MINOR
	for (index in 0..(width / step).toInt()) verticalLine(index * step, color(index))
	for (index in 0..(height / step).toInt()) horizontalLine(index * step, color(index))
}

internal fun Canvas.drawGuides(snapping: HudSnapping) {
	val vertical = snapping.x.edgeGuides + listOfNotNull((platform.scaledWidth / 2 - 0.25).takeIf { snapping.x.centred })
	val horizontal = snapping.y.edgeGuides + listOfNotNull((platform.scaledHeight / 2 - 0.25).takeIf { snapping.y.centred })
	for (x in vertical) {
		rectangle(x - KEYLINE, 0.0, KEYLINE * 3, platform.scaledHeight, colorScheme.black.withAlpha(FAINT))
		verticalLine(x, colorScheme.white)
	}
	for (y in horizontal) {
		rectangle(0.0, y - KEYLINE, platform.scaledWidth, KEYLINE * 3, colorScheme.black.withAlpha(FAINT))
		horizontalLine(y, colorScheme.white)
	}
}

private fun Canvas.verticalLine(x: Double, color: Color) = rectangle(x, 0.0, 0.5, platform.scaledHeight, color)

private fun Canvas.horizontalLine(y: Double, color: Color) = rectangle(0.0, y, platform.scaledWidth, 0.5, color)

internal fun Canvas.drawOutline(box: HudBox, state: OutlineState) {
	val lit = state.selected || state.drag != null || box.contains(state.pointerX, state.pointerY)
	val color = if (lit) colorScheme.white else colorScheme.white.withAlpha(FAINT)
	at(box.x - HudBox.FRAME, box.y - HudBox.FRAME) {
		val width = box.width + HudBox.FRAME * 2
		val height = box.height + HudBox.FRAME * 2
		if (box.mod.locked.value) dashedOutline(width, height, color) else outline(0.0, 0.0, width, height, 0.5, color)
	}
	if (box.mod.locked.value) drawLockBadge(box) else if (lit) HudCorner.entries.forEach { drawHandle(box, it, state) }
}

private fun Canvas.dashedOutline(width: Double, height: Double, color: Color) {
	for (x in dashes(width)) {
		rectangle(x, 0.0, minOf(DASH, width - x), 0.5, color)
		rectangle(x, height - 0.5, minOf(DASH, width - x), 0.5, color)
	}
	for (y in dashes(height)) {
		rectangle(0.0, y, 0.5, minOf(DASH, height - y), color)
		rectangle(width - 0.5, y, 0.5, minOf(DASH, height - y), color)
	}
}

private fun dashes(length: Double) = generateSequence(0.0) { it + DASH_STEP }.takeWhile { it < length }

private fun Canvas.drawHandle(box: HudBox, corner: HudCorner, state: OutlineState) {
	val near = state.drag?.corner == corner || corner.isNear(box, state.pointerX, state.pointerY)
	val size = if (near) HANDLE_SIZE + 1.0 else HANDLE_SIZE
	at(corner.x(box), corner.y(box)) {
		rectangle(-size / 2 - KEYLINE, -size / 2 - KEYLINE, size + KEYLINE * 2, size + KEYLINE * 2, colorScheme.black)
		rectangle(-size / 2, -size / 2, size, size, colorScheme.white)
	}
}

private fun Canvas.drawLockBadge(box: HudBox) =
	at(box.right - LOCK_BADGE_SIZE - 1.0, box.y + 1.0) {
		rectangle(0.0, 0.0, LOCK_BADGE_SIZE, LOCK_BADGE_SIZE, colorScheme.surface, 1.0)
		editorIcon(EditorIcon.LOCKED, 1.0, 1.0, LOCK_BADGE_SIZE - 2.0)
	}

internal fun Canvas.drawLabelChip(box: HudBox) {
	val name = box.mod.displayName
	val coordinates = "${box.x.roundToInt()}, ${box.y.roundToInt()}"
	val nameWidth = textWidth(name, CHIP_TEXT_SCALE)
	val width = nameWidth + 4.0 + textWidth(coordinates, CHIP_TEXT_SCALE) + CHIP_PADDING * 2
	val y = if (box.chipFitsAbove) box.y - HudBox.FRAME - HudBox.CHIP_SPACE else box.bottom + HudBox.FRAME + HudBox.CHIP_GAP
	val x = (box.x - HudBox.FRAME).coerceIn(0.0, (platform.scaledWidth - width).coerceAtLeast(0.0))
	at(x, y) {
		val textTop = (HudBox.CHIP_HEIGHT - textHeight * CHIP_TEXT_SCALE) / 2
		rectangle(0.0, 0.0, width, HudBox.CHIP_HEIGHT, colorScheme.surface, Theme.CONTROL_RADIUS)
		text(name, CHIP_PADDING, textTop, colorScheme.white, CHIP_TEXT_SCALE)
		text(coordinates, CHIP_PADDING + nameWidth + 4.0, textTop, colorScheme.silver, CHIP_TEXT_SCALE)
	}
}
