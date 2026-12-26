package com.github.conditioner.artemis.ui.style

import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class FieldStyles(base: FieldStyles? = null) : ComponentStyles(base) {
	var focusColor: Color by styled { colorScheme.accent }
	var outlined: Boolean by styled { false }

	init {
		if (base == null) {
			backgroundColor = colorScheme.control
			border = Border(colorScheme.border)
			borderRadius = Theme.CONTROL_RADIUS
			padding = Padding(right = 6.0, left = 6.0)
		}
	}
}
