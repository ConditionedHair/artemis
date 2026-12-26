package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal const val RAIL_WIDTH = 120.0

internal fun railBackground(): Array<Component<*>> {
	val inside = MenuScreen.PANEL_HEIGHT - Theme.STROKE * 2
	return arrayOf(
		Block().configure {
			bounds = BoundingBox(Theme.STROKE, Theme.STROKE, RAIL_WIDTH - Theme.STROKE, inside)
			style {
				backgroundColor = colorScheme.ink
				borderRadius = Theme.PANEL_RADIUS
			}
		},
		Block().configure {
			bounds = BoundingBox(RAIL_WIDTH - 12.0, Theme.STROKE, 12.0, inside)
			style { backgroundColor = colorScheme.ink }
		},
		Block().configure {
			bounds = BoundingBox(x = RAIL_WIDTH, width = Theme.STROKE, height = MenuScreen.PANEL_HEIGHT)
			style { backgroundColor = colorScheme.border }
		},
	)
}

internal class RailItem(label: String, private val count: (() -> Int)? = null) : Button(label) {
	var selected = false
	private val tint = Animated(0.0, MotionToken.QUICK, essential = true)

	override fun render(renderer: GuiRenderer) {
		tint.animateTo(if (selected) 1.0 else if (hovered || focused) 0.5 else 0.0)
		val strength = tint.value
		if (strength > 0.0) {
			surface(renderer, Motion.mix(colorScheme.ink, colorScheme.selected, strength), borderColor = null)
		}
		val number = count?.invoke()?.toString().orEmpty()
		val numberLeft = measuredWidth - 6.0 - renderer.stringWidth(number) * 0.7
		val label = renderer.fitText(text, (numberLeft - 8.0) / 0.85)
		val labelColor =
			when {
				!effectiveEnabled -> colorScheme.muted
				selected -> colorScheme.accentHover
				else -> colorScheme.text
			}
		text(renderer, label, 8.0, (measuredHeight - renderer.fontHeight * 0.85) / 2, labelColor, 0.85)
		text(renderer, number, numberLeft, (measuredHeight - renderer.fontHeight * 0.7) / 2, colorScheme.muted, 0.7)
	}
}
