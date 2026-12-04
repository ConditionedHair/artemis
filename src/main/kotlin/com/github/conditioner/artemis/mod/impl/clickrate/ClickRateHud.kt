package com.github.conditioner.artemis.mod.impl.clickrate

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class ClickRateHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
	private val presentation = ClickRatePresentation()
	private var current = ClickRateDisplay("0 | 0", true)

	init {
		KeystrokesInput.registerEvents()
		EventManager.register(this, this::sampleInput)
	}

	private fun options() =
		ClickRateOptions(
			settings.getInt("button"),
			settings.get("divider", String::class.java),
			settings.getDouble("hideAfter"),
		)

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

	override fun buildContent(group: ElementGroup) {
		val display = display
		if (!display.visible) return
		HudElements.addBackground(this, group)
		if (settings.getInt("mode") == 2) {
			group.addChild(
				MultiTextElement(
					"text", 0.0, 0.0, 1.0, 1.0, Color.WHITE,
					HudElements.text(settings, "cps", display.text, HudElements.TEXT_PADDING, HudElements.TEXT_PADDING, "cps"),
				)
			)
		} else {
			HudElements.addCenteredValue(this, group, display.text, "cps", "CPS: ", " CPS")
		}
	}

	override val width: Double
		get() = HudElements.textWidth(
			if (settings.getInt("mode") == 2) display.text
			else HudElements.valueText(settings, display.text, "CPS: ", " CPS")
		)

	override val height: Double
		get() = HudElements.textHeight()

	override val displayName: String = "CPS"

	override val id: String = "CPSDisplay"

	override val supportedVersions: Array<String>
		get() = arrayOf("1.8.9")

	companion object {
		private val defaultSettings = createDefaultSettings()
		private val defaultSettingsSections = createSettingsSections()

		private fun createDefaultSettings(): HashMap<String, Any> =
			hashMapOf(
				"mode" to 2,
				"button" to 2,
				"divider" to " | ",
				"hideAfter" to 0.0,
				"backgroundColor" to Color(0, 0, 0),
				"backgroundChroma" to false,
				"backgroundAlpha" to 128,
				"tagColor" to Color.WHITE,
				"tagChroma" to false,
				"tagAlpha" to 255,
				"cpsColor" to Color.WHITE,
				"cpsChroma" to false,
				"cpsAlpha" to 255,
			)

		private fun createSettingsSections(): ArrayList<SettingsSection> =
			arrayListOf(
				SettingsGroup(
					8.0,
					ChoiceSettingControl("Mode", 20.0, "mode", "CPS: 6", "6 CPS", "Value only"),
					ChoiceSettingControl("Button", 20.0, "button", "Left (Attack)", "Right (Use)", "Both"),
					TextSettingControl("CPS Button Divider", "divider"),
					SliderSettingControl("Hide After (seconds, 0 = always show)", "hideAfter", 0.0, 30.0),
				),
				SettingsGroup(
					8.0,
					ColorSettingControl(
						"Background Color",
						"backgroundColor",
						"backgroundAlpha",
						"backgroundChroma",
					),
					SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
					ColorSettingControl("CPS Tag Color", "tagColor", "tagAlpha", "tagChroma"),
					ColorSettingControl("CPS Color", "cpsColor", "cpsAlpha", "cpsChroma"),
				),
			)
	}
}
