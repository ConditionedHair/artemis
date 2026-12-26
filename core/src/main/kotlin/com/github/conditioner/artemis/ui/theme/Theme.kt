package com.github.conditioner.artemis.ui.theme

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.style.ButtonStyles
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.FieldStyles

open class Theme(val colorScheme: ColorScheme = ColorScheme()) {
	protected open val componentStyles: Map<Class<out Component<*>>, (ComponentStyles?) -> ComponentStyles> =
		mapOf(
			Button::class.java to { ButtonStyles(it as ButtonStyles?) },
			TextField::class.java to { FieldStyles(it as FieldStyles?) },
		)

	internal fun createStyles(component: Component<*>, base: ComponentStyles? = null): ComponentStyles {
		val type = generateSequence<Class<*>>(component.javaClass) { it.superclass }.firstOrNull { it in componentStyles }
		return componentStyles[type]?.invoke(base) ?: ComponentStyles(base)
	}

	companion object {
		const val PANEL_RADIUS = 10.0
		const val CONTROL_RADIUS = 5.0
		const val CARD_RADIUS = 7.0
		const val STROKE = 0.5
	}
}
