package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle

/** Shared layout only; retained controls own their typed state and callbacks. */
internal fun settingRow(text: String, width: Double, control: Element): Row =
	Row().apply {
		this.width = width
		gap = 10.0
		padding = 6.0
		background = Theme.surface
		borderColor = Theme.border
		cornerRadius = Theme.CONTROL_RADIUS
		add(Text(text).apply { fillWidth = true })
		control.width = if (control is Toggle) 30.0 else minOf(120.0, width * 0.42)
		control.height = 20.0
		add(control)
	}
