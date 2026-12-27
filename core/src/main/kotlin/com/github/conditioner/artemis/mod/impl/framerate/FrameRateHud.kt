package com.github.conditioner.artemis.mod.impl.framerate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.perf.FramePhaseCsv
import com.github.conditioner.artemis.perf.FramePhases
import com.github.conditioner.artemis.perf.GuiDrawCalls
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import java.awt.Color

class FrameRateHud : HudMod(), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.BEFORE, "Mode", TagPosition.entries, { label.example(it, "60") })
	val format = settings.string("format", "#fps", "Format String")

	init {
		settings.hint("Tokens: #fps #avg #med #p50 #p95 #p99")
		settings.hint("#low1 (1% low), #low01 (0.1% low), #cst (%)")
	}

	val updateRate = settings.double("updateRate", 1.0, "Update Rate (seconds, 0 = every frame)", 0.0..5.0)
	val accuracy = settings.choice("accuracy", 0, "Accuracy", (0..8).map { it.toString() })
	val trailingZeros = settings.boolean("trailingZeros", true, "Trailing Zeros")
	val smoothFps = settings.booleanAsInt("smoothFps", false, "Smooth FPS (legacy)")

	init {
		settings.group()
	}

	val colorByValue = settings.boolean("colorByValue", false, "Color By Value")

	init {
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val tagStyle = settings.colorStyle("tag", Color.WHITE, "FPS Tag Color")
	val fpsStyle = settings.colorStyle("fps", Color.WHITE, "FPS Color")

	init {
		settings.group()
		settings.hint("Quality: half usual FPS = 0%, usual = 100%")
	}

	val qualityMin = settings.double("qualityMin", 0.0, "Minimum Quality (%)", 0.0..100.0)
	val qualityMax = settings.double("qualityMax", 100.0, "Maximum Quality (%)", 0.0..100.0)
	val hideAbove = settings.int("hideAbove", 0, "Hide Above FPS (0 = always show)", 0..100000)

	init {
		settings.group()
		settings.hint("Frame phases: #render #overlay #gui (ms), #calls")
	}

	val recordPhases = settings.boolean("recordPhases", false, "Record Frame Phases (CSV)")

	init {
		settings.hint("Writes one row per second to .cache/perf")
	}

	private var fps = 0
	private val statistics = FrameStatistics()
	private val cache = FrameRateCache()

	init {
		EventManager.register(this::updateFPS)
		EventManager.register(this::sampleFrame)
	}

	private fun options() =
		FrameRateOptions(
			format.value,
			accuracy.value,
			trailingZeros.value,
			updateRate.value,
			colorByValue.value,
			qualityMin.value,
			qualityMax.value,
			hideAbove.value,
			fpsStyle.alpha.value,
		)

	private val display: FrameRateDisplay
		get() =
			if (showPreview)
				FrameRateCache.present(
					141,
					FrameData.PREVIEW,
					144.0,
					options(),
					FrameDiagnostics.PREVIEW,
				)
					.copy(visible = true)
			else cache.display

	private fun diagnostics() = FrameDiagnostics(FramePhases.latest, GuiDrawCalls.lastTotal)

	override fun Canvas.render() {
		val display = display
		if (!display.visible) return
		drawBackground()
		drawTagged(label, mode.value, display.text, tagStyle, fpsStyle, display.color)
	}

	override val width: Double
		get() = HudElements.textWidth(label.join(mode.value, display.text))

	override val height: Double
		get() = HudElements.textHeight()

	fun updateFPS(event: TickEvent) {
		val currentFps = ArtemisClient.platform.observations.fps
		if (smoothFps.value) fps += currentFps.compareTo(fps)
		else fps = currentFps
	}

	fun sampleFrame(event: RenderGuiEvent) {
		val now = System.nanoTime()
		val options = options()
		statistics.record(now, "#low" in options.template && enabled.value)
		val currentFps = if (smoothFps.value) fps else ArtemisClient.platform.observations.fps
		cache.update(
			now,
			currentFps,
			statistics.latest,
			statistics.baseline,
			options,
			diagnostics(),
		)
		if (recordPhases.value)
			FramePhaseCsv.append(
				now,
				FramePhases.latest,
				GuiDrawCalls.lastTotal,
				FramePhases.discarded,
			)
	}

	companion object : ModDescriptor {
		private val label = HudTag("FPS: ", " FPS")

		override val id = "FPSDisplay"
		override val displayName = "FPS"
		override val description = "Frame rate, with optional smoothing."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)
	}
}
