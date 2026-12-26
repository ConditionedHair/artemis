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
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.IntegerSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class FrameRateHud : HudMod(), ModDescriptor by Companion {
	val smoothFps = settings.booleanAsInt("smoothFps", false)
	val mode =
		settings.choice("mode", TagPosition.BEFORE) { label.example(it, "60") }
	val format = settings.string("format", "#fps")
	val updateRate = settings.double("updateRate", 1.0)
	val accuracy = settings.choice("accuracy", 0, *(0..8).map { it.toString() }.toTypedArray())
	val trailingZeros = settings.boolean("trailingZeros", true)
	val colorByValue = settings.boolean("colorByValue", false)
	val qualityMin = settings.double("qualityMin", 0.0)
	val qualityMax = settings.double("qualityMax", 100.0)
	val hideAbove = settings.int("hideAbove", 0)
	val recordPhases = settings.boolean("recordPhases", false)
	val tagStyle = settings.colorStyle("tag", Color.WHITE)
	val fpsStyle = settings.colorStyle("fps", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				ChoiceSettingControl("Mode", mode),
				TextSettingControl("Format String", format),
				hint("Tokens: #fps #avg #med #p50 #p95 #p99"),
				hint("#low1 (1% low), #low01 (0.1% low), #cst (%)"),
				SliderSettingControl("Update Rate (seconds, 0 = every frame)", updateRate, 0.0, 5.0),
				ChoiceSettingControl("Accuracy", accuracy),
				BooleanSettingControl("Trailing Zeros", trailingZeros),
				BooleanSettingControl("Smooth FPS (legacy)", smoothFps),
			),
			SettingsGroup(
				BooleanSettingControl("Color By Value", colorByValue),
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("FPS Tag Color", tagStyle),
				ColorSettingControl("FPS Color", fpsStyle),
			),
			SettingsGroup(
				hint("Quality: half usual FPS = 0%, usual = 100%"),
				SliderSettingControl("Minimum Quality (%)", qualityMin, 0.0, 100.0),
				SliderSettingControl("Maximum Quality (%)", qualityMax, 0.0, 100.0),
				IntegerSettingControl("Hide Above FPS (0 = always show)", hideAbove, 0..100000),
			),
			SettingsGroup(
				hint("Frame phases: #render #overlay #gui (ms), #calls"),
				BooleanSettingControl("Record Frame Phases (CSV)", recordPhases),
				hint("Writes one row per second to .cache/perf"),
			),
		)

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

		private fun hint(label: String) =
			object : SettingsContent(label) {
				override fun createView(width: Double): Component<*> = Label(text)
			}
	}
}
