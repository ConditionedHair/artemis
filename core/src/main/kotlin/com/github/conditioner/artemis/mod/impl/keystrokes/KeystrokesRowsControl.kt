package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class KeystrokesRowsControl(
	private val order: Setting<List<KeystrokesLayout.Row>>,
	private val shown: Map<KeystrokesLayout.Row, Setting<Boolean>>,
) : SettingsContent("Rows (toggle and reorder)") {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			layout { direction = Direction.VERTICAL }
			children(KeystrokesLayout.Row.entries.indices.flatMap { listOf(row(it, width), line(width)) })
		}

	private fun line(width: Double) =
		Block().configure {
			bounds = BoundingBox(width = width, height = Theme.STROKE)
			style { backgroundColor = colorScheme.line }
		}

	private fun row(index: Int, width: Double) =
		Block().configure {
			bounds = BoundingBox(width = width, height = 29.5)
			layout {
				justify = Justify.CENTER
				gap = Gap(4.0)
			}
			children(
				Toggle(shown.getValue(order.value[index]).value).configure {
					fillWidth = true
					onChange { shown.getValue(order.value[index]).value = it }
					on<Updated> {
						val item = order.value[index]
						text = item.title
						checked = shown.getValue(item).value
					}
				},
				Button("Up", ButtonLook.GHOST).configure {
					bounds.width = 28.0
					enabled = index > 0
					on<Clicked> { move(index, index - 1) }
				},
				Button("Down", ButtonLook.GHOST).configure {
					bounds.width = 28.0
					enabled = index < KeystrokesLayout.Row.entries.lastIndex
					on<Clicked> { move(index, index + 1) }
				},
			)
		}

	private fun move(from: Int, to: Int) {
		if (to !in order.value.indices) return
		order.value = order.value.toMutableList().apply { add(to, removeAt(from)) }
	}
}
