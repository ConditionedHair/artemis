package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded
import com.github.conditioner.artemis.util.withAlpha
import java.awt.Color
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ICON_RESOURCE = "hud-editor-actions.png"
private const val CHIP_TEXT_SCALE = 0.8
private const val CHIP_PADDING = 5.0
private const val LOCK_BADGE_SIZE = 7.0
private const val HANDLE_SIZE = 3.5
private const val DASH = 2.0
private const val DASH_STEP = 3.5
private const val LOCK_REACH = 5.0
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
) {
	fun isLit(box: HudBox) = selected || drag != null || box.contains(pointerX, pointerY)

	fun isNear(box: HudBox, corner: HudCorner) = drag?.corner == corner || corner.isNear(box, pointerX, pointerY)
}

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

internal fun Canvas.drawGrid(motion: GridMotion) {
	if (motion.opacity <= 0.0) return
	val width = platform.scaledWidth
	val height = platform.scaledHeight
	val step = HudSnapping.GRID_STEP
	val reachX = width / 2 * motion.reach
	val reachY = height / 2 * motion.reach
	val left = width / 2 - reachX
	val top = height / 2 - reachY
	fun color(index: Int) = (if (index % 4 == 0) GRID_MAJOR else GRID_MINOR).faded(motion.opacity)
	for (index in 0..(width / step).toInt()) {
		if (abs(index * step - width / 2) <= reachX) rectangle(index * step, top, 0.5, reachY * 2, color(index))
	}
	for (index in 0..(height / step).toInt()) {
		if (abs(index * step - height / 2) <= reachY) rectangle(left, index * step, reachX * 2, 0.5, color(index))
	}
}

internal fun HudSnapping.guideLines(): List<GuideLine> {
	val snapping = this
	val vertical = snapping.x.edgeGuides + listOfNotNull((platform.scaledWidth / 2 - 0.25).takeIf { snapping.x.centred })
	val horizontal = snapping.y.edgeGuides + listOfNotNull((platform.scaledHeight / 2 - 0.25).takeIf { snapping.y.centred })
	return vertical.map { GuideLine(vertical = true, it) } + horizontal.map { GuideLine(vertical = false, it) }
}

internal fun Canvas.drawGuide(guide: GuideMotion.Guide) {
	val position = guide.line.position
	val length = if (guide.line.vertical) platform.scaledHeight else platform.scaledWidth
	val start = guide.origin * (1 - guide.share)
	val size = length * guide.share
	val keyline = colorScheme.black.withAlpha(FAINT)
	if (guide.line.vertical) {
		rectangle(position - KEYLINE, start, KEYLINE * 3, size, keyline)
		rectangle(position, start, KEYLINE, size, colorScheme.white)
	} else {
		rectangle(start, position - KEYLINE, size, KEYLINE * 3, keyline)
		rectangle(start, position, size, KEYLINE, colorScheme.white)
	}
}

internal fun Canvas.drawOutline(box: HudBox, state: OutlineState, motion: OutlineMotion) {
	val color = colorScheme.white.withAlpha(Motion.mix(FAINT.toDouble(), 255.0, motion.lit).roundToInt())
	at(box.x - HudBox.FRAME, box.y - HudBox.FRAME) {
		val width = box.width + HudBox.FRAME * 2
		val height = box.height + HudBox.FRAME * 2
		if (box.mod.locked.value) dashedOutline(width, height, color) else outline(0.0, 0.0, width, height, 0.5, color)
	}
	if (state.selected && motion.lock < 1.0) drawLockingFrame(box, motion.lock)
	if (box.mod.locked.value) drawLockBadge(box)
	if (motion.handles > 0.0) HudCorner.entries.forEach { drawHandle(box, it, motion) }
}

private fun Canvas.drawLockingFrame(box: HudBox, share: Double) {
	val reach = HudBox.FRAME + LOCK_REACH * (1 - share)
	at(box.x - reach, box.y - reach) {
		outline(0.0, 0.0, box.width + reach * 2, box.height + reach * 2, 0.5, colorScheme.white.faded(share))
	}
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

private fun Canvas.drawHandle(box: HudBox, corner: HudCorner, motion: OutlineMotion) {
	val size = (HANDLE_SIZE + motion.near(corner)) * motion.handles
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

internal fun Canvas.drawLabelChip(box: HudBox, motion: SelectionMotion) {
	val name = box.mod.displayName
	val coordinates = "${box.x.roundToInt()}, ${box.y.roundToInt()}"
	val nameWidth = textWidth(name, CHIP_TEXT_SCALE)
	val width = nameWidth + 4.0 + textWidth(coordinates, CHIP_TEXT_SCALE) + CHIP_PADDING * 2
	val y = if (box.chipFitsAbove) box.y - HudBox.FRAME - HudBox.CHIP_SPACE else box.bottom + HudBox.FRAME + HudBox.CHIP_GAP
	val x = (box.x - HudBox.FRAME).coerceIn(0.0, (platform.scaledWidth - width).coerceAtLeast(0.0))
	at(x, y + motion.rise) {
		val textTop = (HudBox.CHIP_HEIGHT - textHeight * CHIP_TEXT_SCALE) / 2
		rectangle(0.0, 0.0, width, HudBox.CHIP_HEIGHT, colorScheme.surface.faded(motion.opacity), Theme.CONTROL_RADIUS)
		text(name, CHIP_PADDING, textTop, colorScheme.white.faded(motion.opacity), CHIP_TEXT_SCALE)
		text(coordinates, CHIP_PADDING + nameWidth + 4.0, textTop, colorScheme.silver.faded(motion.opacity), CHIP_TEXT_SCALE)
	}
}
