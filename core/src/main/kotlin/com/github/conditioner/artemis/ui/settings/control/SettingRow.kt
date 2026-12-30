package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Slider
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal fun settingRow(text: String, width: Double, control: Component<*>): Component<*> {
	val renderer = ScreenController.renderer
	if (control.bounds.width <= 0.0) control.bounds.width = control.naturalWidth(renderer).coerceAtMost(width)
	val labelWidth = renderer.stringWidth(text) * Theme.BODY_SIZE
	val stacked = labelWidth + GAP + control.bounds.width > width
	if (stacked && (control is Slider || control is TextField)) control.bounds.width = width
	return SettingRow(text, width, control, stacked)
}

private class SettingRow(text: String, width: Double, control: Component<*>, stacked: Boolean) :
	ComponentWithChildren<ComponentStyles>() {
	init {
		bounds.width = width
		layout {
			gap = Gap(if (stacked) STACKED_GAP else GAP)
			if (stacked) direction = Direction.VERTICAL else justify = Justify.CENTER
		}
		if (stacked) style { padding = Padding(top = STACKED_PADDING, bottom = STACKED_PADDING - STACKED_GAP) } else bounds.height = HEIGHT
		children(
			Label(text).configure {
				fillWidth = true
				style { fontSize = Theme.BODY_SIZE }
			},
			control,
		)
	}

	override fun render(renderer: GuiRenderer) =
		rectangle(renderer, 0.0, measuredHeight - Theme.STROKE, measuredWidth, Theme.STROKE, colorScheme.line)

	private companion object {
		const val HEIGHT = 30.0
		const val STACKED_GAP = 2.0
		const val STACKED_PADDING = 8.0
	}
}

private const val GAP = 10.0
