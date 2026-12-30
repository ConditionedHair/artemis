package com.github.conditioner.artemis.ui.splash

import com.github.conditioner.artemis.ui.motion.Easing
import com.github.conditioner.artemis.ui.motion.Easings
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.BladeMark
import com.github.conditioner.artemis.ui.render.FadedRenderer
import com.github.conditioner.artemis.ui.render.FlaredWordmark
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.util.faded
import java.awt.Color
import kotlin.math.exp
import kotlin.math.pow

class SplashAnimation(private val fadeInMillis: Double = 0.0) {
	private var startNanos: Long? = null
	private var previousNanos = 0L
	private var dismissedNanos: Long? = null
	private var completed = false
	private var reported = 0.0
	private var shown = 0.0
	private var enteringMillis = 0.0
	private var opacity = 1.0
	private var opacityAtDismissal = 1.0

	val entering: Boolean
		get() = completed && shown >= 1.0

	var finished = false
		private set

	fun report(progress: Double) {
		if (!completed && progress > reported) reported = progress.coerceAtMost(1.0)
	}

	fun complete() {
		completed = true
	}

	fun dismiss() {
		if (!completed || dismissedNanos != null) return
		dismissedNanos = Motion.now()
		opacityAtDismissal = opacity
	}

	fun draw(renderer: GuiRenderer, width: Double, height: Double) {
		if (finished) return
		val now = Motion.now()
		val elapsed = millisBetween(startNanos ?: now.also { startNanos = it; previousNanos = it }, now)
		advance(millisBetween(previousNanos, now).coerceIn(0.0, LONGEST_STEP_MILLIS), elapsed)
		previousNanos = now
		opacity = sceneOpacity(now, elapsed)
		if (finished || width <= 0.0 || height <= 0.0) return

		val scene = FadedRenderer(renderer)
		scene.alpha = opacity
		val unit = minOf(width / SCENE_WIDTH, height / SCENE_HEIGHT)
		val placement = placement(width, height, unit)
		drawBackground(scene, placement, width, height)
		drawMark(scene, placement, unit, elapsed)
		drawName(scene, width / 2, height / 2 + NAME_OFFSET * unit, unit, elapsed)
	}

	private fun advance(frameMillis: Double, elapsed: Double) {
		if (entering) {
			enteringMillis += frameMillis
			return
		}
		if (!Motion.reduced && elapsed < LINE_MILLIS) return
		val target = if (completed) 1.0 else reported
		val eased = (target - shown) * (1 - exp(-frameMillis / SMOOTHING_MILLIS))
		val step = if (completed) maxOf(eased, frameMillis / SLOWEST_OPENING_MILLIS) else eased
		shown = (shown + step).coerceAtMost(maxOf(target, shown))
	}

	private fun sceneOpacity(now: Long, elapsed: Double): Double {
		val arriving = Motion.segment(elapsed, 0.0, fadeInMillis, Easings.linear, essential = true)
		val leaving = if (Motion.reduced) Motion.segment(enteringMillis, 0.0, FADE_MILLIS, Easings.exit, essential = true) else 0.0
		val dismissing = dismissedNanos?.let {
			Motion.segment(millisBetween(it, now), 0.0, FADE_MILLIS, Easings.exit, essential = true)
		} ?: 0.0
		finished = leaving >= 1.0 || dismissing >= 1.0 || enteringMillis >= ENTER_MILLIS
		return minOf(arriving * (1 - leaving), opacityAtDismissal * (1 - dismissing))
	}

	private fun placement(width: Double, height: Double, unit: Double): BladeMark.Placement {
		val travel = if (Motion.reduced) 0.0
		else Motion.segment(enteringMillis, HOLD_MILLIS, ENTER_MILLIS - HOLD_MILLIS, travelEasing)
		val cover = maxOf(width / SCENE_WIDTH, height / SCENE_HEIGHT)
		val from = MARK_SCALE * unit
		val scale = from * (ARRIVED_SCALE * cover / from).pow(travel)
		val middle = height / 2 + Motion.mix(MARK_OFFSET * unit, 0.0, travel)
		return BladeMark.Placement(width / 2, middle - FOCUS_Y * scale, scale, if (Motion.reduced) 1.0 else shown)
	}

	private fun drawBackground(renderer: GuiRenderer, placement: BladeMark.Placement, width: Double, height: Double) {
		val revealed = if (Motion.reduced) 0.0
		else Motion.segment(enteringMillis, REVEAL_START, REVEAL_MILLIS, Easings.linear)
		if (revealed <= 0.0) {
			renderer.drawRectangle(0.0, 0.0, width, height, background)
			return
		}
		BladeMark.drawSurround(renderer, placement, width, height, background)
		if (revealed < 1.0) BladeMark.drawOpening(renderer, placement, background.faded(1 - revealed))
	}

	private fun drawMark(renderer: GuiRenderer, placement: BladeMark.Placement, unit: Double, elapsed: Double) {
		val drawn = Motion.segment(elapsed, 0.0, LINE_MILLIS, Easings.standard)
		if (drawn < 1.0) {
			val x = placement.x(BladeMark.CENTER_X)
			val foot = placement.y(Motion.mix(BladeMark.APEX_Y, BladeMark.FOOT_Y, drawn))
			renderer.drawLine(x, placement.y(BladeMark.APEX_Y), x, foot, HAIRLINE * unit, ink)
			return
		}
		val hairline = if (Motion.reduced) 0.0 else HAIRLINE * unit * (1 - shown)
		BladeMark.draw(renderer, placement, ink, hairline)
	}

	private fun drawName(renderer: GuiRenderer, x: Double, baseline: Double, unit: Double, elapsed: Double) {
		val arriving = Motion.segment(elapsed, NAME_START, LINE_MILLIS - NAME_START, Easings.linear, essential = true)
		val leaving = Motion.segment(enteringMillis, REVEAL_START, NAME_FADE_MILLIS, Easings.linear, essential = true)
		val visible = arriving * if (Motion.reduced) 1.0 else 1 - leaving
		if (visible <= 0.0) return
		FlaredWordmark.draw(renderer, x, baseline, unit) { letter ->
			val lit = (shown * FlaredWordmark.length - letter).coerceIn(0.0, 1.0)
			Motion.mix(background, ink, Motion.mix(UNLIT, 1.0, lit)).faded(visible)
		}
	}

	companion object {
		val background = Color(0x050505)

		private val ink = Color(0xfafafa)
		private val travelEasing = Easing { it * it * (3 - 2 * it) }

		private const val SCENE_WIDTH = 1280.0
		private const val SCENE_HEIGHT = 720.0
		private const val LONGEST_STEP_MILLIS = 50.0
		private const val SMOOTHING_MILLIS = 120.0
		private const val SLOWEST_OPENING_MILLIS = 420.0
		private const val LINE_MILLIS = 700.0
		private const val HOLD_MILLIS = 140.0
		private const val ENTER_MILLIS = 900.0
		private const val REVEAL_START = 60.0
		private const val REVEAL_MILLIS = 220.0
		private const val NAME_START = 280.0
		private const val NAME_FADE_MILLIS = 200.0
		private const val FADE_MILLIS = 160.0
		private const val FOCUS_Y = 34.0
		private const val MARK_SCALE = 3.6
		private const val ARRIVED_SCALE = 60.0
		private const val MARK_OFFSET = -58.0
		private const val NAME_OFFSET = 92.0
		private const val HAIRLINE = 1.4
		private const val UNLIT = 0.2

		private fun millisBetween(from: Long, to: Long): Double = (to - from) / 1_000_000.0
	}
}
