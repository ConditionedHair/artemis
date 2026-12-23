package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Segmented
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle

internal fun settingRow(text: String, width: Double, control: Element): Row =
	Row().apply {
		this.width = width
		gap = 10.0
		padding = 6.0
		background = Theme.surface
		borderColor = Theme.border
		cornerRadius = Theme.CARD_RADIUS
		add(
			Text(text).apply {
				scale = 0.9
				fillWidth = true
			}
		)
		when {
			control is Toggle -> control.width = 26.0
			control is Segmented<*> || control.width > 0.0 -> Unit
			else -> control.width = minOf(130.0, width * 0.45)
		}
		control.height = 20.0
		add(control)
	}
