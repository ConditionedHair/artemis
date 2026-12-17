package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.settings.ChoiceSetting
import com.github.conditioner.artemis.ui.control.CycleButton
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Choice
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Segmented
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

open class ChoiceSettingControl(
	text: String,
	height: Double,
	private val setting: ChoiceSetting<*>,
) : SettingControl(text, height, setting) {
	private val modes: List<String> = setting.labels()

	private lateinit var modeSelector: CycleButton

	override fun createView(mod: ConfigurableMod, width: Double): Element {
		if (modes.size in 2..4) {
			val segmented =
				Segmented(modes.indices.toList(), setting.index, { modes[it] }) { setting.index = it }
			if (segmented.fits(ScreenController.renderer, width * 0.58)) {
				segmented.onUpdate = { if (segmented.value != setting.index) segmented.value = setting.index }
				return settingRow(text, width, segmented)
			}
		}
		val choice =
			Choice(modes.indices.toList(), setting.index, { modes.getOrNull(it) ?: "No choices" }) {
				setting.index = it
			}
		choice.enabled = modes.isNotEmpty()
		choice.onUpdate = { choice.value = setting.index }
		return settingRow(text, width, choice)
	}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		super.buildContent(group)
		val fontHeight = ArtemisClient.platform.font.fontHeight
		modeSelector =
			CycleButton(
				"toggle",
				width / 6.0 * 4.0,
				height / 2.0 - (fontHeight + 3) / 2.0,
				1.0,
				1.0,
				Color.WHITE,
				modes.size,
			)
		group.addChildren(
			TextElement(
				"text",
				text,
				width / 26.0,
				height / 2.0 - fontHeight / 2.0,
				1.0,
				1.0,
				Color(225, 225, 225),
			),
			modeSelector,
		)
		addModeLabels()
	}

	private fun addModeLabels() {
		for ((index, mode) in modes.withIndex()) {
			val textX = 30.0 - ArtemisClient.platform.font.getStringWidth(mode) / 2.0
			modeSelector.addChild(
				TextElement(index.toString(), mode, textX, 2.0, 1.0, 1.0, Color(225, 225, 225))
			)
		}
	}

	override var values: Array<Any?>
		get() = arrayOf(modeSelector.value)
		set(value) {
			modeSelector.value = value[0] as Int
		}
}
