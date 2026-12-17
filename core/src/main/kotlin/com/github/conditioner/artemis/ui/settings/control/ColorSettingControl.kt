package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.ui.Palette
import com.github.conditioner.artemis.ui.control.ColorPicker
import com.github.conditioner.artemis.ui.control.CycleButton
import com.github.conditioner.artemis.ui.control.VerticalSlider
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.ColorField
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Slider
import com.github.conditioner.artemis.ui.retained.Swatches
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle
import java.awt.Color

/** Expandable colour, opacity and chroma control for one [ColorStyle]. */
open class ColorSettingControl(text: String, private val style: ColorStyle) :
	SettingControl(text, COLLAPSED_HEIGHT, style.color, style.alpha, style.chroma) {
	private var expanded = false
	private lateinit var mod: ConfigurableMod
	private var restoreValues = false
	private lateinit var color: Color
	private var transparency = 0
	private var chroma = false
	private lateinit var colorPicker: ColorPicker
	private lateinit var opacitySlider: VerticalSlider
	private lateinit var chromaToggle: CycleButton

	override fun createView(mod: ConfigurableMod, width: Double): Element {
		val details =
			Column().apply {
				this.width = width
				visible = false
			}
		val chroma = Toggle(style.chroma.value) { style.chroma.value = it }
		val picker = ColorField {
			style.color.value = Color(it.red, it.green, it.blue)
			style.alpha.value = it.alpha
			style.chroma.value = false
			chroma.checked = false
		}
		val opacity =
			Slider(style.alpha.value.toDouble(), 0.0..255.0) { style.alpha.value = it.toInt() }
		fun syncColor() {
			val color = style.color.value
			val setted = Color(color.red, color.green, color.blue, style.alpha.value)
			if (picker.value != setted) picker.value = setted
		}
		syncColor()
		picker.fillWidth = true
		picker.onUpdate = ::syncColor
		opacity.onUpdate = { opacity.value = style.alpha.value.toDouble() }
		chroma.onUpdate = { chroma.checked = style.chroma.value }
		details.add(picker)
		details.add(settingRow("Opacity", width, opacity))
		details.add(settingRow("Chroma", width, chroma))
		val caption = text
		val swatches =
			Swatches(PRESETS, style.color.value) {
				style.color.value = Color(it.red, it.green, it.blue)
				style.chroma.value = false
			}
				.apply { onUpdate = { value = style.color.value } }
		// The chip shows the live colour (cycling for chroma) and opens the full editor.
		val custom =
			Button("") { details.visible = !details.visible }
				.apply {
					this.width = 20.0
					this.height = 20.0
					padding = 0.0
					add(
						Box().apply {
							absolute = true
							x = 5.0
							y = 5.0
							this.width = 10.0
							height = 10.0
							cornerRadius = 5.0
							onUpdate = {
								val saved = style.color.value
								background =
									if (style.chroma.value) {
										Color(
											Color.HSBtoRGB(
												(System.currentTimeMillis() % 4000) / 4000f,
												0.8f,
												0.8f,
											)
										)
									} else saved
								borderColor = if (details.visible) Theme.accent else Theme.line
							}
						}
					)
				}
		val header =
			Row().apply {
				gap = 4.0
				padding = 0.0
				this.width = Swatches.STEP * PRESETS.size + 4.0 + 20.0
				add(swatches)
				add(custom)
			}
		return Column().apply {
			this.width = width
			gap = 3.0
			add(settingRow(caption, width, header))
			add(details)
		}
	}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		this.mod = mod
		if (firstLoad) {
			expanded = false
			height = COLLAPSED_HEIGHT
		}
		super.buildContent(group)
		group.addChild(TextElement("text", text, width / 26.0, 2.0, 1.0, 1.0, Color(225, 225, 225)))
		val pickerX = width / 5.0 * 3.0
		if (expanded) {
			addExpandedControls(group, pickerX)
			restoreControlValues()
		} else {
			val preview =
				if (chroma) chromaPreview() else style.color.value
			addColorSwatch(group, pickerX, 2.5, preview)
		}
	}

	private fun addExpandedControls(group: ElementGroup, pickerX: Double) {
		colorPicker =
			ColorPicker(
				"toggle",
				pickerX,
				4.0,
				50.0,
				50.0,
				1.0,
				1.0,
				"colorPicker.png",
				600.0,
				388.0,
			)
		opacitySlider = createOpacitySlider(pickerX + 60.0)
		chromaToggle = createChromaToggle(pickerX - 20.0)
		group.addChildren(
			colorPicker,
			HollowRectangleElement("border", pickerX, 4.0, 50.0, 50.0, 0.5, Color(40, 40, 40)),
			opacitySlider,
			TextElement("chromaText", "Chroma", pickerX - 60.0, 20.0, 1.0, 1.0, Palette.MAIN),
			chromaToggle,
		)
		addColorSwatch(group, pickerX - 20.0, 35.0, color)
	}

	private fun createOpacitySlider(x: Double): VerticalSlider =
		VerticalSlider(
			"slide",
			x,
			4.0,
			1.0,
			1.0,
			Color(40, 40, 40),
			HollowRectangleElement("border", 0.0, 0.0, 10.0, 50.0, Color.WHITE),
			RectangleElement("slider", 0.0, 0.0, 10.0, 1.0, Color.WHITE),
		)

	private fun createChromaToggle(x: Double): CycleButton =
		CycleButton(
			"chroma",
			x,
			20.0,
			1.0,
			1.0,
			Color.WHITE,
			2,
			RectangleElement("0", 0.0, 0.0, 10.0, 10.0, Color(80, 80, 80)),
			RectangleElement("1", 0.0, 0.0, 10.0, 10.0, Color(150, 150, 150)),
		)

	private fun addColorSwatch(group: ElementGroup, x: Double, y: Double, color: Color) {
		val preview = Color(color.red, color.green, color.blue, transparency)
		group.addChildren(
			RectangleElement("color", x, y, 10.0, 10.0, preview),
			HollowRectangleElement("square", x, y, 10.0, 10.0, 0.5, Color(40, 40, 40)),
		)
	}

	private fun restoreControlValues() {
		if (restoreValues) {
			colorPicker.value = color
			opacitySlider.value = transparency / 255.0
			chromaToggle.value = if (chroma) 1 else 0
			restoreValues = false
		}
	}

	override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double, panelOffsetY: Double) {
		expanded = mouseY > y + panelOffsetY && mouseY < y + panelOffsetY + height
		height = if (expanded) EXPANDED_HEIGHT else COLLAPSED_HEIGHT
	}

	override var values: Array<Any?>
		get() {
			if (!expanded) return savedValues()
			color = colorPicker.value
			transparency = (opacitySlider.value * 255.0).toInt()
			chroma = chromaToggle.value == 1
			if (colorPicker.isSelected) {
				chroma = false
				chromaToggle.value = 0
			}
			restoreValues = true
			return arrayOf(color, transparency, chroma)
		}
		set(value) {
			color = value[0] as Color
			transparency = value[1] as Int
			chroma = value[2] as Boolean
			restoreValues = true
		}

	private fun savedValues(): Array<Any?> =
		arrayOf(
			mod.settings.values[settingKeys[0]],
			mod.settings.values[settingKeys[1]],
			mod.settings.values[settingKeys[2]],
		)

	private fun chromaPreview(): Color {
		val phase = System.currentTimeMillis() % 4000
		return Color(Color.HSBtoRGB(phase.toFloat() / 4000, 0.8F, 0.8F))
	}

	companion object {
		/** White, Moonlight, Gold, Mint, Sky and Ink, as on the settings board. */
		val PRESETS =
			listOf(
				Color(0xffffff),
				Color(0xb9a8ff),
				Color(0xffd36b),
				Color(0x9ee6b8),
				Color(0x8fd3ff),
				Color(0x0e0e12),
			)

		private const val COLLAPSED_HEIGHT = 15.0
		private const val EXPANDED_HEIGHT = 60.0
	}
}
