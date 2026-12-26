package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ColorField
import com.github.conditioner.artemis.ui.component.impl.Slider
import com.github.conditioner.artemis.ui.component.impl.Swatches
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.style.Border
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.opaque
import com.github.conditioner.artemis.util.withAlpha
import java.awt.Color

class ColorSettingControl(text: String, private val colors: ColorStyle) : SettingsContent(text) {
	override fun createView(width: Double): Component<*> {
		val details = details(width)
		return Block().configure {
			bounds.width = width
			layout {
				direction = Direction.VERTICAL
				gap = Gap(3.0)
			}
			children(settingRow(this@ColorSettingControl.text, width, header(details)), details)
		}
	}

	private fun header(details: Block) =
		Block().configure {
			bounds.width = Swatches.STEP * PRESETS.size + 4.0 + 20.0
			layout {
				justify = Justify.CENTER
				gap = Gap(4.0)
			}
			children(
				Swatches(PRESETS, colors.color.value).configure {
					onChange(::choose)
					on<Updated> { value = colors.color.value }
				},
				Button().configure {
					bounds = BoundingBox(width = 20.0, height = 20.0)
					on<Clicked> { details.visible = !details.visible }
					children(preview(details))
				},
			)
		}

	private fun preview(details: Block) =
		Block().configure {
			bounds = BoundingBox(5.0, 5.0, 10.0, 10.0)
			style { borderRadius = 5.0 }
			on<Updated> {
				style {
					backgroundColor = colors.base()
					border = Border(if (details.visible) colorScheme.accent else colorScheme.line)
				}
			}
		}

	private fun details(width: Double) =
		Block().configure {
			bounds.width = width
			visible = false
			layout {
				direction = Direction.VERTICAL
				gap = Gap(6.0)
			}
			children(
				ColorField(savedColor()).configure {
					fillWidth = true
					onChange {
						choose(it)
						colors.alpha.value = it.alpha
					}
					on<Updated> { savedColor().let { if (value != it) value = it } }
				},
				settingRow(
					"Opacity",
					width,
					Slider(colors.alpha.value.toDouble(), 0.0..255.0).configure {
						onChange { colors.alpha.value = it.toInt() }
						on<Updated> { value = colors.alpha.value.toDouble() }
					},
				),
				settingRow(
					"Chroma",
					width,
					Toggle(colors.chroma.value).configure {
						onChange { colors.chroma.value = it }
						on<Updated> { checked = colors.chroma.value }
					},
				),
			)
		}

	private fun choose(color: Color) {
		colors.color.value = color.opaque()
		colors.chroma.value = false
	}

	private fun savedColor(): Color = colors.color.value.withAlpha(colors.alpha.value)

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
