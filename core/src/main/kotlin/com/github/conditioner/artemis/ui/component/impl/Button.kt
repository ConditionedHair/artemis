package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ButtonStyles
import com.github.conditioner.artemis.ui.theme.colorScheme

open class Button(var text: String = "") : ComponentWithChildren<ButtonStyles>() {
	private val hoverFade = Animated(0.0, MotionToken.QUICK, essential = true)

	init {
		focusable = true
		layout = StackLayout()
		on<Pressed> { it.consume() }
		on<KeyPressed> {
			if (it.key == KeyMapping.KEY_ENTER || it.key == KeyMapping.KEY_SPACE) {
				it.consume()
				if (!it.repeated) click()
			}
		}
	}

	private fun click() = emit(Clicked((left + right) / 2, (top + bottom) / 2, 0))

	fun primary() {
		style {
			backgroundColor = colorScheme.accent
			color = colorScheme.accentInk
			border = null
			focusColor = null
		}
		hoverStyles { backgroundColor = colorScheme.accentHover }
	}

	protected open fun caption() = text

	override fun intrinsicSize(renderer: GuiRenderer): Size {
		val content = super.intrinsicSize(renderer)
		return Size(maxOf(72.0, renderer.stringWidth(text) + 20.0, content.width), maxOf(24.0, content.height))
	}

	override fun render(renderer: GuiRenderer) {
		hoverFade.animateTo(if (pressed || focused || hovered) 1.0 else 0.0)
		val idle = baseStyles.backgroundColor ?: colorScheme.control
		val active = hoverStyles.backgroundColor ?: idle
		surface(renderer, if (effectiveEnabled) Motion.mix(idle, active, hoverFade.value) else colorScheme.disabled)
		styles.focusColor?.takeIf { focused }?.let {
			rectangle(renderer, 4.0, measuredHeight - 2.0, (measuredWidth - 8.0).coerceAtLeast(0.0), 1.0, it)
		}
		val caption = renderer.fitText(caption(), measuredWidth - 8.0)
		text(
			renderer,
			caption,
			maxOf(4.0, (measuredWidth - renderer.stringWidth(caption)) / 2),
			(measuredHeight - renderer.fontHeight) / 2,
			if (effectiveEnabled) styles.color else colorScheme.muted,
		)
	}
}
