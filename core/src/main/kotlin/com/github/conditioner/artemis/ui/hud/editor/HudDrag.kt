package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.mod.HudMod
import kotlin.math.hypot

internal enum class HudCorner(val isLeft: Boolean, val isTop: Boolean) {
	BOTTOM_RIGHT(isLeft = false, isTop = false),
	TOP_RIGHT(isLeft = false, isTop = true),
	TOP_LEFT(isLeft = true, isTop = true),
	BOTTOM_LEFT(isLeft = true, isTop = false);

	fun x(box: HudBox) = if (isLeft) box.x - HudBox.FRAME else box.right + HudBox.FRAME

	fun y(box: HudBox) = if (isTop) box.y - HudBox.FRAME else box.bottom + HudBox.FRAME

	fun isNear(box: HudBox, x: Double, y: Double) = hypot(x - x(box), y - y(box)) < GRAB_RADIUS

	private companion object {
		const val GRAB_RADIUS = 2.5
	}
}

internal sealed class HudDrag(val mod: HudMod) {
	open val corner: HudCorner? = null

	abstract fun update(mouseX: Double, mouseY: Double, snapping: HudSnapping)

	companion object {
		fun grab(box: HudBox, mouseX: Double, mouseY: Double): HudDrag? {
			val corner = HudCorner.entries.firstOrNull { it.isNear(box, mouseX, mouseY) }
			return when {
				corner != null -> HudResize(box.mod, corner, mouseX)
				box.contains(mouseX, mouseY) -> HudMove(box, mouseX, mouseY)
				else -> null
			}
		}
	}
}

private class HudMove(box: HudBox, mouseX: Double, mouseY: Double) : HudDrag(box.mod) {
	private val grabX = mouseX - box.x
	private val grabY = mouseY - box.y

	override fun update(mouseX: Double, mouseY: Double, snapping: HudSnapping) {
		val box = mod.box()
		mod.moveTo(snapping.x.place(mouseX - grabX, box.width), snapping.y.place(mouseY - grabY, box.height))
	}
}

private class HudResize(mod: HudMod, override val corner: HudCorner, private val startMouseX: Double) : HudDrag(mod) {
	private val startScale = mod.scale.value

	private class Side(start: Double, private val size: Double, scale: Double, private val movesStart: Boolean) {
		private val fixed = if (movesStart) start + size * scale else start

		fun movingEdge(scale: Double) = if (movesStart) fixed - size * scale else fixed + size * scale

		fun scaleAt(edge: Double) = (if (movesStart) fixed - edge else edge - fixed) / size

		fun start(scale: Double) = if (movesStart) movingEdge(scale) else fixed
	}

	override fun update(mouseX: Double, mouseY: Double, snapping: HudSnapping) = mod.withLayout {
		val box = mod.box()
		val horizontal = Side(box.x, mod.realWidth, mod.scale.value, corner.isLeft)
		val vertical = Side(box.y, mod.realHeight, mod.scale.value, corner.isTop)
		val outward = if (corner.isLeft) startMouseX - mouseX else mouseX - startMouseX
		var scale = (startScale + outward / mod.realWidth).coerceIn(SCALE_RANGE)
		if (snapping.mode == SnapMode.GRID) {
			val line = HudSnapping.nearestGridLine(horizontal.movingEdge(scale))
			scale = horizontal.scaleAt(line).coerceIn(SCALE_RANGE)
		}
		scale = snapScale(snapping.x, horizontal, scale)
		scale = snapScale(snapping.y, vertical, scale)
		mod.scale.value = scale
		mod.moveTo(horizontal.start(scale), vertical.start(scale))
	}

	private fun snapScale(axis: SnapAxis, side: Side, scale: Double): Double =
		axis.snapEdge(side.movingEdge(scale)) { side.scaleAt(it) in SCALE_RANGE }?.let(side::scaleAt) ?: scale

	private companion object {
		val SCALE_RANGE = 0.5..2.0
	}
}
