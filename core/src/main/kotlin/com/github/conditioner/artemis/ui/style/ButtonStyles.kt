package com.github.conditioner.artemis.ui.style

import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class ButtonStyles(base: ButtonStyles? = null) : ComponentStyles(base) {
	var focusColor: Color? by styled { colorScheme.accent }

	init {
		if (base == null) {
			backgroundColor = colorScheme.control
			border = Border(colorScheme.border)
			borderRadius = Theme.CONTROL_RADIUS
		} else {
			backgroundColor = colorScheme.hover
		}
	}
}
