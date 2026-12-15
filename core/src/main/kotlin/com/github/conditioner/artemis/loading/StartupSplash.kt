package com.github.conditioner.artemis.loading

import com.github.conditioner.artemis.loading.SplashFrame.Batch
import com.github.conditioner.artemis.loading.SplashFrame.Quad
import kotlin.math.roundToInt

/** A one-shot splash driven by startup hooks on the render thread. */
class StartupSplash(
	private val renderer: Renderer,
	private val versionLabel: String,
	private val light: Boolean = System.getProperty("artemis.splash.theme") == "light",
	private val reducedMotion: Boolean = java.lang.Boolean.getBoolean("artemis.splash.reducedMotion"),
) {
	/** Owns native state, presentation and textures. All calls are on the render thread. */
	interface Renderer {
		val ready: Boolean

		/** Draw one frame, restore native state and present it before returning. */
		fun render(frame: SplashFrame)

		/** Release any resources acquired by render, including on a failed frame. */
		fun release()
	}

	private var progress: StartupProgress? = null
	private var lastFrame = Long.MIN_VALUE
	private var stopped = false

	fun stage(milestone: Int) {
		if (stopped) return
		val now = System.nanoTime()
		if (milestone == 0 && progress == null) progress = StartupProgress(now)
		val current = progress ?: return
		current.advance(milestone, now)
		render(current, force = true)
	}

	fun pulse() {
		progress?.let { render(it, force = false) }
	}

	fun finish() {
		val current = progress ?: return
		try {
			current.finish()
			render(current, force = true)
		} finally {
			stop()
		}
	}

	private fun render(current: StartupProgress, force: Boolean) {
		val now = System.nanoTime()
		if (!force && lastFrame != Long.MIN_VALUE && now - lastFrame < 16_666_667) return
		try {
			if (!renderer.ready) return
			lastFrame = now
			renderer.render(frame(current, now))
		} catch (failure: Exception) {
			System.err.println("[Artemis] Startup splash disabled: $failure")
			stop()
		}
	}

	private fun stop() {
		if (stopped) return
		stopped = true
		progress = null
		try {
			renderer.release()
		} catch (failure: Exception) {
			System.err.println("[Artemis] Startup splash cleanup failed: $failure")
		}
	}

	private fun frame(current: StartupProgress, now: Long): SplashFrame {
		val background = if (light) 0xf4f3ef else 0x151617
		val ink = if (light) 0x292a2b else 0xedece8
		val muted = if (light) 0x6e706b else 0x92938f
		val rule = if (light) 0xd7d8d2 else 0x343638
		val accent = if (light) 0x7f77dd else 0xafa9ec
		val mark = if (light) SplashTexture.LIGHT_MARK else SplashTexture.MARK
		val fraction = current.displayedFraction(now, reducedMotion)
		return SplashFrame(
			background,
			listOf(
				text("Artemis client", 42.0, 43.0, 12.0, muted),
				text(versionLabel, 918.0, 43.0, 12.0, muted, align = 1.0),
				Batch(0xffffff, mark, listOf(Quad(408.0, 162.0, 552.0, 306.0))),
				text("artemis", 480.0, 354.0, 35.0, ink, align = .5, spacing = 8.0),
				Batch(rule, null, listOf(Quad(300.0, 424.0, 660.0, 426.0))),
				Batch(accent, null, listOf(Quad(300.0, 424.0, 300 + 360 * fraction, 426.0))),
				text(current.label, 300.0, 455.0, 12.0, muted),
				text("${(fraction * 100).roundToInt()}%", 660.0, 455.0, 12.0, muted, align = 1.0),
			),
		)
	}

	private fun text(value: String, x: Double, baseline: Double, size: Double, rgb: Int, align: Double = 0.0, spacing: Double = 0.0): Batch {
		val scale = size / 52
		val indices = value.map { (if (it in ' '..'~') it else '?').code - 32 }
		val width = indices.sumOf { widths[it] } * scale + (indices.size - 1).coerceAtLeast(0) * spacing
		var left = x - width * align
		val top = baseline - 58 * scale
		val quads = indices.map { index ->
			val u = index % 16 * 64.0 / SplashTexture.FONT_WIDTH
			val v = index / 16 * 80.0 / SplashTexture.FONT_HEIGHT
			val cellWidth = widths[index] + 4
			val quad = Quad(
				left - 2 * scale, top, left + (cellWidth - 2) * scale, top + 80 * scale,
				u, v, u + cellWidth.toDouble() / SplashTexture.FONT_WIDTH, v + 80.0 / SplashTexture.FONT_HEIGHT,
			)
			left += widths[index] * scale + spacing
			quad
		}
		return Batch(rgb, SplashTexture.FONT, quads)
	}

	private companion object {
		val widths by lazy {
			checkNotNull(StartupSplash::class.java.getResourceAsStream("/startup-font-widths.txt"))
				.bufferedReader(Charsets.US_ASCII)
				.use { it.readText().trim().split(Regex("\\s+")).map(String::toInt).toIntArray() }
				.also { check(it.size == 95 && it.all { width -> width in 0..60 }) }
		}
	}
}
