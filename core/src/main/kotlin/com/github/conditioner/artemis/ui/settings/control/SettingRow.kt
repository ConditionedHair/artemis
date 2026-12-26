package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Segmented
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.style.Border
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal fun settingRow(text: String, width: Double, control: Component<*>): Block =
	Block().configure {
		bounds.width = width
		layout {
			justify = Justify.CENTER
			gap = Gap(10.0)
		}
		style {
			padding = Padding(6.0)
			backgroundColor = colorScheme.surface
			border = Border(colorScheme.border)
			borderRadius = Theme.CARD_RADIUS
		}
		when {
			control is Toggle -> control.bounds.width = 26.0
			control is Segmented<*> || control.bounds.width > 0.0 -> Unit
			else -> control.bounds.width = minOf(130.0, width * 0.45)
		}
		control.bounds.height = 20.0
		children(
			Label(text).configure {
				fillWidth = true
				style { fontSize = 0.9 }
			},
			control,
		)
	}
