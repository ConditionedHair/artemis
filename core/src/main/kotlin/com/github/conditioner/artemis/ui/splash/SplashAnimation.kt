package com.github.conditioner.artemis.ui.splash

import com.github.conditioner.artemis.ui.motion.Easings
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.FadedRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.MoonshotMark
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

class SplashAnimation(private val fadeInMillis: Double = 0.0) {
	private class Star(val x: Double, val y: Double, val radius: Double)

	private class Stage(width: Double, height: Double) {
		val scale = minOf(width / SCENE_WIDTH, height / SCENE_HEIGHT)
		private val left = (width - SCENE_WIDTH * scale) / 2
		private val top = (height - SCENE_HEIGHT * scale) / 2

		fun x(sceneX: Double) = left + sceneX * scale

		fun y(sceneY: Double) = top + sceneY * scale
	}

	private var startNanos: Long? = null
	private var previousNanos = 0L
	private var endingNanos: Long? = null
	private var dismissedNanos: Long? = null
	private var completed = false
	private var reported = 0.0
	private var shown = 0.0
	private var shownAtEnding = 0.0
	private var opacity = 1.0
	private var opacityAtDismissal = 1.0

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
		if (completed && endingNanos == null) {
			endingNanos = now
			shownAtEnding = shown
		}
		val ending = endingNanos?.let { millisBetween(it, now) }
		advanceProgress(millisBetween(previousNanos, now), ending)
		previousNanos = now
		opacity = sceneOpacity(now, elapsed, ending)
		if (finished || width <= 0.0 || height <= 0.0) return

		val scene = FadedRenderer(renderer)
		scene.alpha = opacity
		val stage = Stage(width, height)
		scene.drawRectangle(0.0, 0.0, width, height, Theme.ink)
		drawStars(scene, width, height, stage.scale, elapsed)
		drawRing(scene, stage, elapsed, ending)
		if (ending != null && (Motion.reduced || ending >= MARK_START)) {
			MoonshotMark.draw(
				scene,
				stage.x(MARK_X),
				stage.y(MARK_Y),
				MARK_SIZE * stage.scale,
				ending - MARK_START,
				drawMoon = false,
			)
		}
		drawMoon(scene, stage, elapsed, ending)
		if (ending != null) drawWordmark(scene, stage, ending)
	}

	private fun advanceProgress(frameMillis: Double, ending: Double?) {
		shown = if (ending != null) {
			Motion.mix(shownAtEnding, 1.0, Motion.segment(ending, 0.0, FILL_MILLIS, Easings.standard))
		} else {
			val step = 1 - exp(-frameMillis.coerceIn(0.0, LONGEST_STEP_MILLIS) / SMOOTHING_MILLIS)
			shown + (reported - shown) * step
		}
	}

	private fun sceneOpacity(now: Long, elapsed: Double, ending: Double?): Double {
		val entering = Motion.segment(elapsed, 0.0, fadeInMillis, Easings.linear, essential = true)
		val leaving = if (ending == null) 0.0
		else Motion.segment(ending, REVEAL_START, REVEAL_MILLIS, Easings.exit, essential = true)
		val dismissing = dismissedNanos?.let {
			Motion.segment(millisBetween(it, now), 0.0, DISMISS_MILLIS, Easings.exit, essential = true)
		} ?: 0.0
		finished = leaving >= 1.0 || dismissing >= 1.0
		return minOf(entering * (1 - leaving), opacityAtDismissal * (1 - dismissing))
	}

	private fun drawStars(renderer: GuiRenderer, width: Double, height: Double, scale: Double, elapsed: Double) {
		renderer.drawDiscs(
			stars.mapIndexed { index, star ->
				val twinkle = if (Motion.reduced) 0.0 else 0.16 * sin(elapsed / 900 + index * 1.7)
				GuiRenderer.Disc(
					star.x / SCENE_WIDTH * width,
					star.y / SCENE_HEIGHT * height,
					star.radius * scale,
					Theme.text.withOpacity(0.32 + twinkle),
				)
			}
		)
	}

	private fun drawRing(renderer: GuiRenderer, stage: Stage, elapsed: Double, ending: Double?) {
		val appearing = Motion.segment(elapsed, 60.0, 260.0, Easings.linear, essential = true)
		val fading = if (ending == null) 0.0
		else Motion.segment(ending, 0.0, 340.0, Easings.linear, essential = true)
		val visible = appearing * (1 - fading)
		if (visible <= 0.0) return
		val growth = if (ending == null || Motion.reduced) 0.0
		else 40 * Motion.segment(ending, 0.0, 420.0, Easings.standard)
		val centerX = stage.x(MOON_X)
		val centerY = stage.y(MOON_Y)
		val outer = (RING_RADIUS + growth + RING_WIDTH / 2) * stage.scale
		val inner = (RING_RADIUS + growth - RING_WIDTH / 2) * stage.scale
		val points = (0..RING_SEGMENTS).flatMap { segment ->
			val angle = Math.PI * 2 * segment / RING_SEGMENTS
			listOf(
				centerX + cos(angle) * outer to centerY + sin(angle) * outer,
				centerX + cos(angle) * inner to centerY + sin(angle) * inner,
			)
		}
		renderer.drawTriangleStrip(points, Theme.line.withOpacity(visible))
	}

	private fun drawMoon(renderer: GuiRenderer, stage: Stage, elapsed: Double, ending: Double?) {
		val presence = Motion.segment(elapsed, 0.0, ENTRANCE_MILLIS, Easings.standard, essential = true)
		val grown = Motion.mix(0.92, 1.0, Motion.segment(elapsed, 0.0, ENTRANCE_MILLIS, Easings.standard))
		var travel = 0.0
		var pulse = 0.0
		var craters = if (fadeInMillis <= 0.0) 1.0
		else Motion.segment(elapsed, fadeInMillis, CRATER_MILLIS, Easings.linear, essential = true)
		if (ending != null) {
			travel = Motion.segment(ending, 140.0, 520.0, Easings.standard)
			pulse = 0.045 * sin(Math.PI * Motion.segment(ending, 0.0, 220.0, Easings.linear))
			craters *= 1 - Motion.segment(ending, 140.0, 240.0, Easings.linear)
		}
		WaxingMoon.draw(
			renderer,
			stage.x(Motion.mix(MOON_X, HOME_X, travel)),
			stage.y(Motion.mix(MOON_Y, HOME_Y, travel)),
			Motion.mix(MOON_RADIUS * grown, HOME_RADIUS, travel) * (1 + pulse) * stage.scale,
			shown,
			craters,
			presence,
		)
	}

	private fun drawWordmark(renderer: GuiRenderer, stage: Stage, ending: Double) {
		val scale = WORD_WIDTH * stage.scale / renderer.stringWidth("artemis").coerceAtLeast(1)
		MoonshotMark.drawWordmark(
			renderer,
			stage.x((SCENE_WIDTH - WORD_WIDTH) / 2),
			stage.y(WORD_BASELINE) - 10 * scale,
			scale,
			ending + 300,
		)
	}

	private companion object {
		const val SCENE_WIDTH = 1280.0
		const val SCENE_HEIGHT = 720.0
		const val LONGEST_STEP_MILLIS = 100.0
		const val SMOOTHING_MILLIS = 120.0
		const val FILL_MILLIS = 120.0
		const val ENTRANCE_MILLIS = 320.0
		const val CRATER_MILLIS = 160.0
		const val REVEAL_START = 1_600.0
		const val REVEAL_MILLIS = 300.0
		const val DISMISS_MILLIS = 160.0
		const val MOON_X = 640.0
		const val MOON_Y = 330.0
		const val MOON_RADIUS = 132.0
		const val HOME_X = 697.75
		const val HOME_Y = 243.25
		const val HOME_RADIUS = 17.5
		const val RING_RADIUS = 156.0
		const val RING_WIDTH = 2.0
		const val RING_SEGMENTS = 96
		const val MARK_START = 200.0
		const val MARK_X = 556.0
		const val MARK_Y = 210.0
		const val MARK_SIZE = 168.0
		const val WORD_WIDTH = 276.0
		const val WORD_BASELINE = 488.0

		val stars = listOf(
			Star(92.0, 88.0, 1.6), Star(214.0, 236.0, 1.1), Star(318.0, 120.0, 1.3), Star(402.0, 330.0, 1.0),
			Star(168.0, 418.0, 1.4), Star(486.0, 64.0, 1.1), Star(566.0, 142.0, 1.0), Star(742.0, 86.0, 1.4),
			Star(838.0, 214.0, 1.0), Star(930.0, 96.0, 1.2), Star(1046.0, 300.0, 1.5), Star(1128.0, 132.0, 1.1),
			Star(1204.0, 246.0, 1.3), Star(1172.0, 470.0, 1.0), Star(1010.0, 520.0, 1.3), Star(880.0, 618.0, 1.1),
			Star(1096.0, 650.0, 1.5), Star(728.0, 668.0, 1.0), Star(420.0, 610.0, 1.2), Star(262.0, 560.0, 1.0),
			Star(70.0, 650.0, 1.3), Star(902.0, 396.0, 1.0), Star(352.0, 470.0, 1.1), Star(1236.0, 600.0, 1.0),
		)

		fun millisBetween(from: Long, to: Long): Double = (to - from) / 1_000_000.0

		fun Color.withOpacity(opacity: Double) =
			Color(red, green, blue, (255 * opacity.coerceIn(0.0, 1.0)).roundToInt())
	}
}
