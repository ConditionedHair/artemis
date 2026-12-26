package com.github.conditioner.artemis.mod.impl.clickrate

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.HudTag
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class ClickRateHud : HudMod(), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.NONE) { label.example(it, "6") }
	val button = settings.choice("button", 2, "Left (Attack)", "Right (Use)", "Both")
	val divider = settings.string("divider", " | ")
	val hideAfter = settings.double("hideAfter", 0.0)
	val tag = settings.colorStyle("tag", Color.WHITE)
	val cps = settings.colorStyle("cps", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				ChoiceSettingControl("Mode", mode),
				ChoiceSettingControl("Button", button),
				TextSettingControl("CPS Button Divider", divider),
				SliderSettingControl("Hide After (seconds, 0 = always show)", hideAfter, 0.0, 30.0),
			),
			SettingsGroup(
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("CPS Tag Color", tag),
				ColorSettingControl("CPS Color", cps),
			),
		)

	private val presentation = ClickRatePresentation()
	private var current = ClickRateDisplay("0 | 0", true)

	init {
		KeystrokesInput.registerEvents()
		EventManager.register(this::sampleInput)
	}

	private fun options() =
		ClickRateOptions(button.value, divider.value, hideAfter.value)

	private val display: ClickRateDisplay
		get() =
			if (showPreview) ClickRateDisplay(ClickRatePresentation.text(9, 4, options()), true)
			else current

	fun sampleInput(event: RenderGuiEvent) {
		current = presentation.update(
			System.nanoTime(),
			KeystrokesInput.cps(Keybind.ATTACK),
			KeystrokesInput.cps(Keybind.USE),
			KeystrokesInput.lastPress(Keybind.ATTACK),
			KeystrokesInput.lastPress(Keybind.USE),
			options(),
		)
	}

	override fun Canvas.render() {
		val display = display
		if (!display.visible) return
		drawBackground()
		drawTagged(label, mode.value, display.text, tag, cps)
	}

	override val width: Double
		get() = HudElements.textWidth(label.join(mode.value, display.text))

	override val height: Double
		get() = HudElements.textHeight()

	companion object : ModDescriptor {
		private val label = HudTag("CPS: ", " CPS")

		override val id = "CPSDisplay"
		override val displayName = "CPS"
		override val description = "Clicks per second for each mouse button."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
