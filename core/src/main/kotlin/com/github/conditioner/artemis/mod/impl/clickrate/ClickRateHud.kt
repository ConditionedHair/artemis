package com.github.conditioner.artemis.mod.impl.clickrate

import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.hud.TagPosition
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class ClickRateHud : HudMod(), ModDescriptor by Companion {
	val mode =
		settings.choice("mode", TagPosition.NONE) {
			when (it) {
				TagPosition.BEFORE -> "CPS: 6"
				TagPosition.AFTER -> "6 CPS"
				TagPosition.NONE -> "Value only"
			}
		}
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

	override fun buildContent(group: ElementGroup) {
		val display = display
		if (!display.visible) return
		HudElements.addBackground(this, group)
		if (mode.value == TagPosition.NONE) {
			group.addChild(
				MultiTextElement(
					0.0, 0.0, 1.0, 1.0, Color.WHITE,
					HudElements.text(cps, display.text, HudElements.TEXT_PADDING, HudElements.TEXT_PADDING),
				)
			)
		} else {
			HudElements.addCenteredValue(
				this, group, display.text, mode.value == TagPosition.BEFORE, tag, cps, "CPS: ", " CPS",
			)
		}
	}

	override val width: Double
		get() = HudElements.textWidth(
			if (mode.value == TagPosition.NONE) display.text
			else HudElements.valueText(mode.value == TagPosition.BEFORE, display.text, "CPS: ", " CPS")
		)

	override val height: Double
		get() = HudElements.textHeight()

	companion object : ModDescriptor {
		override val id = "CPSDisplay"
		override val displayName = "CPS"
		override val description = "Clicks per second for each mouse button."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
