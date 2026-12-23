package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Toggle
import com.github.conditioner.artemis.ui.settings.control.SettingsContent

internal class KeystrokesRowsControl(
	private val order: Setting<List<KeystrokesLayout.Row>>,
	private val shown: Map<KeystrokesLayout.Row, Setting<Boolean>>,
) : SettingsContent("Rows (toggle and reorder)") {
	override fun createView(width: Double): Element {
		val column =
			Column().apply {
				this.width = width
				gap = 4.0
			}
		for (index in KeystrokesLayout.Row.entries.indices) {
			val row =
				Row().apply {
					fillWidth = true
					gap = 4.0
				}
			val toggle =
				Toggle().apply {
					fillWidth = true
					onCheckedChange = { shown.getValue(order.value[index]).value = it }
					onUpdate = {
						val item = order.value[index]
						text = item.title
						checked = shown.getValue(item).value
					}
				}
			fun move(delta: Int) {
				val items = order.value.toMutableList()
				val other = index + delta
				if (other !in items.indices) return
				val item = items[index]
				items[index] = items[other]
				items[other] = item
				order.value = items
			}
			val up = Button("Up") { move(-1) }.apply {
				this.width = 40.0
				enabled = index > 0
			}
			val down = Button("Down") { move(1) }.apply {
				this.width = 40.0
				enabled = index < KeystrokesLayout.Row.entries.lastIndex
			}
			listOf(toggle, up, down).forEach(row::add)
			column.add(row)
		}
		return column
	}
}
