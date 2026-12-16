package com.github.conditioner.artemis.mod.impl.framerate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.perf.FramePhaseCsv
import com.github.conditioner.artemis.perf.FramePhases
import com.github.conditioner.artemis.perf.GuiDrawCalls
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.IntegerSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class FrameRateHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor by Companion {
	private var fps = 0
	private val statistics = FrameStatistics()
	private val cache = FrameRateCache()

	init {
		EventManager.register(this, this::updateFPS)
		EventManager.register(this, this::sampleFrame)
	}

	private fun options() =
		FrameRateOptions(
			settings.get("format", String::class.java),
			settings.getInt("accuracy"),
			settings.getBoolean("trailingZeros"),
			settings.getDouble("updateRate"),
			settings.getBoolean("colorByValue"),
			settings.getDouble("qualityMin"),
			settings.getDouble("qualityMax"),
			settings.getInt("hideAbove"),
			settings.getInt("fpsAlpha"),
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

	private val tag: String
		get() =
			when (settings.getInt("mode")) {
				0 -> "FPS: "
				1 -> " FPS"
				else -> ""
			}

	override fun buildContent(group: ElementGroup) {
		val display = display
		if (!display.visible) return
		HudElements.addBackground(this, group)
		val font = ArtemisClient.platform.font
		val x = (width - font.getStringWidth(tag + display.text)) / 2
		val y = (height - font.fontHeight) / 2
		val tagElement = HudElements.text(settings, "tag", tag, x, y, "tag")
		val valueElement =
			display.color?.let {
				TextElement("fps", display.text, x, y, 1.0, 1.0, it)
			} ?: HudElements.text(settings, "fps", display.text, x, y, "fps")
		val tagFirst = settings.getInt("mode") == 0
		group.addChild(
			MultiTextElement(
				"text",
				0.0,
				0.0,
				1.0,
				1.0,
				Color.WHITE,
				if (tagFirst) tagElement else valueElement,
				if (tagFirst) valueElement else tagElement,
			)
		)
	}

	override val width: Double
		get() = HudElements.textWidth(tag + display.text)

	override val height: Double
		get() = HudElements.textHeight()

	open fun updateFPS(event: TickEvent) {
		val currentFps = ArtemisClient.platform.observations.fps
		if (settings.getInt("smoothFps") == 1) fps += currentFps.compareTo(fps)
		else fps = currentFps
	}

	/** One sample per rendered frame, including when this HUD is disabled or hidden. */
	fun sampleFrame(event: RenderGuiEvent) {
		val now = System.nanoTime()
		val options = options()
		statistics.record(now, "#low" in options.template && settings.getBoolean("enabled"))
		val currentFps = if (settings.getInt("smoothFps") == 1) fps else ArtemisClient.platform.observations.fps
		cache.update(
			now,
			currentFps,
			statistics.latest,
			statistics.baseline,
			options,
			diagnostics(),
		)
		if (settings.getBoolean("recordPhases"))
			FramePhaseCsv.append(
				now,
				FramePhases.latest,
				GuiDrawCalls.lastTotal,
				FramePhases.discarded,
			)
	}



	companion object : ModDescriptor {
		override val displayName = "FPS"
		override val id = "FPSDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		private fun hint(label: String) =
			object : SettingsLabel(label) {
				override fun createView(
					mod: ConfigurableMod,
					width: Double,
				): Element = Text(text)
			}

		private val defaultSettings =
			mapOf<String, Any>(
				"smoothFps" to 0,
				"mode" to 0,
				"format" to "#fps",
				"updateRate" to 1.0,
				"accuracy" to 0,
				"trailingZeros" to true,
				"colorByValue" to false,
				"qualityMin" to 0.0,
				"qualityMax" to 100.0,
				"hideAbove" to 0,
				"recordPhases" to false,
				"backgroundColor" to Color(0, 0, 0),
				"backgroundChroma" to false,
				"backgroundAlpha" to 128,
				"tagColor" to Color.WHITE,
				"tagChroma" to false,
				"tagAlpha" to 255,
				"fpsColor" to Color.WHITE,
				"fpsChroma" to false,
				"fpsAlpha" to 255,
			)
		private val defaultSettingsSections: List<SettingsSection> =
			listOf(
				SettingsGroup(
					8.0,
					ChoiceSettingControl("Mode", 20.0, "mode", "FPS: 60", "60 FPS", "Value only"),
					TextSettingControl("Format String", "format"),
					hint("Tokens: #fps #avg #med #p50 #p95 #p99"),
					hint("#low1 (1% low), #low01 (0.1% low), #cst (%)"),
					SliderSettingControl(
						"Update Rate (seconds, 0 = every frame)",
						"updateRate",
						0.0,
						5.0,
					),
					ChoiceSettingControl(
						"Accuracy",
						20.0,
						"accuracy",
						*(0..8).map { it.toString() }.toTypedArray(),
					),
					BooleanSettingControl("Trailing Zeros", "trailingZeros"),
					BooleanSettingControl("Smooth FPS (legacy)", "smoothFps"),
				),
				SettingsGroup(
					8.0,
					BooleanSettingControl("Color By Value", "colorByValue"),
					ColorSettingControl(
						"Background Color",
						"backgroundColor",
						"backgroundAlpha",
						"backgroundChroma",
					),
					SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
					ColorSettingControl("FPS Tag Color", "tagColor", "tagAlpha", "tagChroma"),
					ColorSettingControl("FPS Color", "fpsColor", "fpsAlpha", "fpsChroma"),
				),
				SettingsGroup(
					8.0,
					hint("Quality: half usual FPS = 0%, usual = 100%"),
					SliderSettingControl("Minimum Quality (%)", "qualityMin", 0.0, 100.0),
					SliderSettingControl("Maximum Quality (%)", "qualityMax", 0.0, 100.0),
					IntegerSettingControl(
						"Hide Above FPS (0 = always show)",
						"hideAbove",
						0..100000,
					),
				),
				SettingsGroup(
					8.0,
					hint("Frame phases: #render #overlay #gui (ms), #calls"),
					BooleanSettingControl("Record Frame Phases (CSV)", "recordPhases"),
					hint("Writes one row per second to .cache/perf"),
				),
			)
	}
}
