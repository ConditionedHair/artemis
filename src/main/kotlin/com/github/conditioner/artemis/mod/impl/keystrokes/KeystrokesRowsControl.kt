package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Toggle
import com.github.conditioner.artemis.ui.settings.control.SettingControl

/** Stable slots avoid rebuilding focused controls when rows move. */
internal class KeystrokesRowsControl :
	SettingControl("Rows (toggle and reorder)", 140.0, "rowOrder") {
	override fun createView(mod: ConfigurableMod, width: Double): Element {
		val column =
			Column().apply {
				this.width = width
				gap = 4.0
			}
		fun order() = KeystrokesLayout.order(mod.settings["rowOrder"] as String)
		for (index in KeystrokesLayout.Row.entries.toTypedArray().indices) {
			val row =
				Row().apply {
					fillWidth = true
					gap = 4.0
				}
			val toggle =
				Toggle().apply {
					fillWidth = true
					onCheckedChange = { mod.settings[order()[index].settingKey] = if (it) 1 else 0 }
					onUpdate = {
						val item = order()[index]
						text = item.title
						checked = mod.settings.getInt(item.settingKey) == 1
					}
				}
			fun move(delta: Int) {
				val items = order().toMutableList()
				val other = index + delta
				if (other !in items.indices) return
				val item = items[index]
				items[index] = items[other]
				items[other] = item
				mod.settings["rowOrder"] = items.joinToString(",") { it.name }
			}
			row.add(toggle)
			row.add(
				Button("Up") { move(-1) }
					.apply {
						this.width = 40.0
						enabled = index > 0
					}
			)
			row.add(
				Button("Down") { move(1) }
					.apply {
						this.width = 40.0
						enabled = index < 4
					}
			)
			column.add(row)
		}
		return column
	}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		// Built-in settings use the retained view exclusively.
	}

	override var values: Array<Any?> = emptyArray()
}
