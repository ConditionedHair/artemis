package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme

class Hairline(private val vertical: Boolean) : Component<ComponentStyles>() {
	private val drawn = Animated(1.0, MotionToken.DRAW)

	fun draw(delayMillis: Long) = drawn.play(0.0, 1.0, delayMillis = Motion.delay(delayMillis))

	override fun render(renderer: GuiRenderer) {
		val share = drawn.value
		val width = if (vertical) measuredWidth else measuredWidth * share
		val height = if (vertical) measuredHeight * share else measuredHeight
		rectangle(renderer, 0.0, 0.0, width, height, colorScheme.line)
	}
}
