package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.settings.control.SettingsContent

internal class KeystrokesRowsControl(
	private val order: Setting<List<KeystrokesLayout.Row>>,
	private val shown: Map<KeystrokesLayout.Row, Setting<Boolean>>,
) : SettingsContent("Rows (toggle and reorder)") {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			layout {
				direction = Direction.VERTICAL
				gap = Gap(4.0)
			}
			children(KeystrokesLayout.Row.entries.indices.map(::row))
		}

	private fun row(index: Int) =
		Block().configure {
			fillWidth = true
			layout {
				justify = Justify.CENTER
				gap = Gap(4.0)
			}
			children(
				Toggle().configure {
					fillWidth = true
					onChange { shown.getValue(order.value[index]).value = it }
					on<Updated> {
						val item = order.value[index]
						text = item.title
						checked = shown.getValue(item).value
					}
				},
				Button("Up").configure {
					bounds.width = 40.0
					enabled = index > 0
					on<Clicked> { move(index, index - 1) }
				},
				Button("Down").configure {
					bounds.width = 40.0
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
