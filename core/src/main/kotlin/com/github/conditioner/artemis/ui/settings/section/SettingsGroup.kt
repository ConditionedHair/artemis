package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.settings.control.SettingsContent

class SettingsGroup : SettingsSection {
	private class Row(
		val control: SettingsContent,
		val versions: List<GameVersion>,
		val shownWhen: (() -> Boolean)?,
	)

	private val rows = mutableListOf<Row>()

	private val supportedRows: List<Row>
		get() = rows.filter { ArtemisClient.version in it.versions }

	override val isEmpty: Boolean
		get() = supportedRows.isEmpty()

	internal fun add(control: SettingsContent, versions: List<GameVersion>, shownWhen: (() -> Boolean)?) {
		rows.add(Row(control, versions, shownWhen))
	}

	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			layout {
				direction = Direction.VERTICAL
			}
			children(supportedRows.map { view(it, width) })
		}

	private fun view(row: Row, width: Double): Component<*> {
		val view = row.control.createView(width)
		val shownWhen = row.shownWhen ?: return view
		return view.configure {
			visible = shownWhen()
			on<Updated> { visible = shownWhen() }
		}
	}
}
