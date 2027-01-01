package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken

internal class OutlineMotion {
	private val litShare = Animated(0.0, MotionToken.TOUCH, essential = true)
	private val lockShare = Animated(1.0, MotionToken.ARRIVE)
	private val handleShare = Animated(0.0, MotionToken.LINE)
	private val nearShares = HudCorner.entries.associateWith { Animated(0.0, MotionToken.TOUCH) }
	private var selected = false

	val lit: Double
		get() = litShare.value

	val lock: Double
		get() = lockShare.value

	val handles: Double
		get() = handleShare.value

	fun near(corner: HudCorner): Double = nearShares.getValue(corner).value

	fun update(box: HudBox, state: OutlineState) {
		val lit = state.isLit(box)
		litShare.animateTo(share(lit))
		handleShare.animateTo(share(lit && !box.mod.locked.value))
		if (state.selected && !selected) lockShare.play(0.0, 1.0)
		selected = state.selected
		nearShares.forEach { (corner, near) -> near.animateTo(share(state.isNear(box, corner))) }
	}

	private fun share(on: Boolean) = if (on) 1.0 else 0.0
}

internal class SelectionMotion {
	private val shown = Animated(0.0, MotionToken.ARRIVE, essential = true)

	var mod: HudMod? = null
		private set

	val opacity: Double
		get() = shown.value

	val rise: Double
		get() = Motion.travel(DISTANCE * (1 - shown.value))

	fun update(selected: HudMod?) {
		if (selected == null) {
			shown.animateTo(0.0, MotionToken.EXIT)
			if (shown.value <= 0.0) mod = null
		} else if (selected != mod || shown.target == 0.0) {
			mod = selected
			shown.play(0.0, 1.0)
		}
	}

	private companion object {
		const val DISTANCE = 3.0
	}
}

internal data class GuideLine(val vertical: Boolean, val position: Double)

internal class GuideMotion {
	class Guide(val line: GuideLine, val origin: Double) {
		internal val growth = Animated(0.0, MotionToken.ARRIVE)

		val share: Double
			get() = growth.value
	}

	private val shown = LinkedHashMap<GuideLine, Guide>()

	val guides: Collection<Guide>
		get() = shown.values

	fun update(lines: List<GuideLine>, dragged: HudBox?) {
		if (dragged != null) {
			for (line in lines) {
				val origin = if (line.vertical) (dragged.y + dragged.bottom) / 2 else (dragged.x + dragged.right) / 2
				shown.getOrPut(line) { Guide(line, origin) }
			}
		}
		for (guide in shown.values) {
			if (guide.line in lines) guide.growth.animateTo(1.0) else guide.growth.animateTo(0.0, MotionToken.EXIT)
		}
		shown.values.removeIf { it.growth.target == 0.0 && it.share <= 0.0 }
	}
}

internal class GridMotion {
	private val shown = Animated(0.0, MotionToken.TOUCH, essential = true)
	private val opened = Animated(0.0, MotionToken.DRAW)

	val opacity: Double
		get() = shown.value

	val reach: Double
		get() = if (Motion.reduced) 1.0 else opened.value

	fun reset() {
		shown.snapTo(0.0)
		opened.snapTo(0.0)
	}

	fun update(on: Boolean) {
		val target = if (on) 1.0 else 0.0
		shown.animateTo(target)
		opened.animateTo(target)
	}
}
