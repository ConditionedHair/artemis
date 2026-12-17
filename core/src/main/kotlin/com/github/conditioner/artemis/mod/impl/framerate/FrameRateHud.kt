package com.github.conditioner.artemis.mod.impl.framerate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.TickEvent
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
import com.github.conditioner.artemis.ui.hud.TagPosition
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

open class FrameRateHud : HudMod(), ModDescriptor by Companion {
	val smoothFps = settings.booleanAsInt("smoothFps", false)
	val mode =
		settings.choice("mode", TagPosition.BEFORE) {
			when (it) {
				TagPosition.BEFORE -> "FPS: 60"
				TagPosition.AFTER -> "60 FPS"
				TagPosition.NONE -> "Value only"
			}
		}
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
				8.0,
				ChoiceSettingControl("Mode", 20.0, mode),
				TextSettingControl("Format String", format),
				hint("Tokens: #fps #avg #med #p50 #p95 #p99"),
				hint("#low1 (1% low), #low01 (0.1% low), #cst (%)"),
				SliderSettingControl("Update Rate (seconds, 0 = every frame)", updateRate, 0.0, 5.0),
				ChoiceSettingControl("Accuracy", 20.0, accuracy),
				BooleanSettingControl("Trailing Zeros", trailingZeros),
				BooleanSettingControl("Smooth FPS (legacy)", smoothFps),
			),
			SettingsGroup(
				8.0,
				BooleanSettingControl("Color By Value", colorByValue),
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("FPS Tag Color", tagStyle),
				ColorSettingControl("FPS Color", fpsStyle),
			),
			SettingsGroup(
				8.0,
				hint("Quality: half usual FPS = 0%, usual = 100%"),
				SliderSettingControl("Minimum Quality (%)", qualityMin, 0.0, 100.0),
				SliderSettingControl("Maximum Quality (%)", qualityMax, 0.0, 100.0),
				IntegerSettingControl("Hide Above FPS (0 = always show)", hideAbove, 0..100000),
			),
			SettingsGroup(
				8.0,
				hint("Frame phases: #render #overlay #gui (ms), #calls"),
				BooleanSettingControl("Record Frame Phases (CSV)", recordPhases),
				hint("Writes one row per second to .cache/perf"),
			),
		)

	private var fps = 0
	private val statistics = FrameStatistics()
	private val cache = FrameRateCache()

	init {
		EventManager.register(this, this::updateFPS)
		EventManager.register(this, this::sampleFrame)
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

	private val tag: String
		get() =
			when (mode.value) {
				TagPosition.BEFORE -> "FPS: "
				TagPosition.AFTER -> " FPS"
				TagPosition.NONE -> ""
			}

	override fun buildContent(group: ElementGroup) {
		val display = display
		if (!display.visible) return
		HudElements.addBackground(this, group)
		val font = ArtemisClient.platform.font
		val x = (width - font.getStringWidth(tag + display.text)) / 2
		val y = (height - font.fontHeight) / 2
		val tagElement = HudElements.text(tagStyle, "tag", tag, x, y)
		val valueElement =
			display.color?.let {
				TextElement("fps", display.text, x, y, 1.0, 1.0, it)
			} ?: HudElements.text(fpsStyle, "fps", display.text, x, y)
		val tagFirst = mode.value == TagPosition.BEFORE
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
		if (smoothFps.value) fps += currentFps.compareTo(fps)
		else fps = currentFps
	}

	/** One sample per rendered frame, including when this HUD is disabled or hidden. */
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
		override val displayName = "FPS"
		override val description get() = "Frame rate, with optional smoothing."
		override val id = "FPSDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		private fun hint(label: String) =
			object : SettingsLabel(label) {
				override fun createView(
					mod: ConfigurableMod,
					width: Double,
				): Element = Text(text)
			}
	}
}
