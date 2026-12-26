package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha
import java.awt.Color
import kotlin.math.roundToInt

private const val ICON_RESOURCE = "hud-editor-actions.png"
private const val CHIP_TEXT_SCALE = 0.6
private const val LOCK_BADGE_SIZE = 7.0
private const val GUIDE_ALPHA = 160
private val GRID_MINOR = Color(255, 255, 255, 14)
private val GRID_MAJOR = Color(255, 255, 255, 30)
private val CHIP_MUTED = Color(0x4a, 0x41, 0x80)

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
	if (snapping.x.centred) verticalLine(platform.scaledWidth / 2 - 0.25, colorScheme.guide)
	if (snapping.y.centred) horizontalLine(platform.scaledHeight / 2 - 0.25, colorScheme.guide)
	val color = colorScheme.accent.withAlpha(GUIDE_ALPHA)
	snapping.x.edgeGuides.forEach { verticalLine(it, color) }
	snapping.y.edgeGuides.forEach { horizontalLine(it, color) }
}

private fun Canvas.verticalLine(x: Double, color: Color) = rectangle(x, 0.0, 0.5, platform.scaledHeight, color)

private fun Canvas.horizontalLine(y: Double, color: Color) = rectangle(0.0, y, platform.scaledWidth, 0.5, color)

internal fun Canvas.drawOutline(box: HudBox, state: OutlineState) {
	val hovered = box.contains(state.pointerX, state.pointerY)
	val dragged = state.drag != null
	val locked = box.mod.locked.value
	if (!locked && (state.selected || dragged || hovered)) HudCorner.entries.forEach { drawHandle(box, it, state) }
	val color =
		when {
			locked -> colorScheme.muted
			dragged || hovered -> colorScheme.accent
			else -> colorScheme.border
		}
	outline(box.x, box.y, box.width, box.height, 0.5, color)
	if (locked) drawLockBadge(box)
}

private fun Canvas.drawHandle(box: HudBox, corner: HudCorner, state: OutlineState) {
	val grabbed = state.drag?.corner == corner
	val size = if (grabbed || corner.isNear(box, state.pointerX, state.pointerY)) 3.5 else 3.0
	val inside = size - 1.2
	at(corner.x(box), corner.y(box)) {
		rectangle(-size / 2, -size / 2, size, size, colorScheme.accent, 0.8)
		rectangle(-inside / 2, -inside / 2, inside, inside, if (grabbed) colorScheme.accent else Color.WHITE, 0.4)
	}
}

private fun Canvas.drawLockBadge(box: HudBox) =
	at(box.right - LOCK_BADGE_SIZE - 1.0, box.y + 1.0) {
		rectangle(0.0, 0.0, LOCK_BADGE_SIZE, LOCK_BADGE_SIZE, colorScheme.surface, 1.5)
		editorIcon(EditorIcon.LOCKED, 1.0, 1.0, LOCK_BADGE_SIZE - 2.0)
	}

internal fun Canvas.drawLabelChip(box: HudBox) {
	val name = box.mod.displayName
	val coordinates = "${box.x.roundToInt()}, ${box.y.roundToInt()}"
	val nameWidth = textWidth(name, CHIP_TEXT_SCALE)
	val width = nameWidth + 4.0 + textWidth(coordinates, CHIP_TEXT_SCALE) + 8.0
	val height = textHeight * CHIP_TEXT_SCALE + 4.0
	val above = box.y - height - 3.0
	val x = box.x.coerceIn(0.0, (platform.scaledWidth - width).coerceAtLeast(0.0))
	at(x, if (above >= 0.0) above else box.bottom + 3.0) {
		rectangle(0.0, 0.0, width, height, colorScheme.accent, 2.5)
		text(name, 4.0, 2.0, colorScheme.accentInk, CHIP_TEXT_SCALE)
		text(coordinates, 8.0 + nameWidth, 2.0, CHIP_MUTED, CHIP_TEXT_SCALE)
	}
}
