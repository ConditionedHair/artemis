package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha

internal class ModuleRow(val mod: ConfigurableMod, width: Double, private val current: () -> Boolean) :
	Button(mod.displayName, ButtonLook.GHOST) {
	private val on = Animated(enabledShare(), MotionToken.TOUCH, essential = true)

	init {
		bounds = BoundingBox(width = width, height = HEIGHT)
		children(
			Toggle(mod.enabled.value).configure {
				bounds = BoundingBox(width - PADDING - Toggle.TRACK_WIDTH, (HEIGHT - TOGGLE_HEIGHT) / 2, Toggle.TRACK_WIDTH, TOGGLE_HEIGHT)
				onChange { mod.enabled.value = it }
				on<Updated> { checked = mod.enabled.value }
			}
		)
	}

	private fun enabledShare() = if (mod.enabled.value) 1.0 else 0.0

	override fun render(renderer: GuiRenderer) {
		on.animateTo(enabledShare())
		val chosen = current()
		when {
			chosen -> rectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, colorScheme.raised)
			highlight > 0.0 -> {
				val fill = colorScheme.hover
				rectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, fill.withAlpha((255 * highlight).toInt()))
			}
		}
		val line = if (chosen) colorScheme.white else colorScheme.line
		rectangle(renderer, 0.0, measuredHeight - Theme.STROKE, measuredWidth, Theme.STROKE, line)
		focusRing(renderer, 3.0, 3.0, measuredWidth - 6.0, measuredHeight - 6.0, Theme.CONTROL_RADIUS)
		UiIcon.forModule(mod.id)
			.draw(
				renderer,
				left + PADDING * worldScale,
				top + (measuredHeight - ICON) / 2 * worldScale,
				ICON * worldScale,
				ICON * worldScale,
				Motion.mix(ICON_OFF, 1.0, on.value),
			)
		val size = Theme.BODY_SIZE
		val space = measuredWidth - NAME_LEFT - PADDING * 2 - Toggle.TRACK_WIDTH
		val ink = Motion.mix(colorScheme.muted, colorScheme.white, on.value)
		text(renderer, renderer.fitText(text, space / size), NAME_LEFT, textTop(renderer, size), ink, size)
	}

	private companion object {
		const val HEIGHT = 24.0
		const val PADDING = 12.0
		const val ICON = 12.0
		const val ICON_OFF = 0.5
		const val NAME_LEFT = 31.0
		const val TOGGLE_HEIGHT = 18.0
	}
}
