package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.ColorStyle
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

class ColorSettingControl(text: String, private val style: ColorStyle) : SettingsContent(text) {
	override fun createView(width: Double): Element {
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

	private companion object {
		val PRESETS =
			listOf(
				Color(0xffffff),
				Color(0xb9a8ff),
				Color(0xffd36b),
				Color(0x9ee6b8),
				Color(0x8fd3ff),
				Color(0x0e0e12),
			)
	}
}
