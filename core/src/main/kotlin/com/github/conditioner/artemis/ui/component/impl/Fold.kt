package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles

internal class Fold(private val content: Component<*>, private val open: () -> Boolean) :
	ComponentWithChildren<ComponentStyles>() {
	private val share = Animated(if (open()) 1.0 else 0.0, MotionToken.FOLD)

	override val clipsChildren: Boolean
		get() = share.value < 1.0

	init {
		bounds.width = content.bounds.width
		children(content)
		refresh()
		on<Updated> { refresh() }
	}

	private fun refresh() {
		share.animateTo(if (open()) 1.0 else 0.0)
		content.opacity = share.value
		val shown = share.target > 0.0 || share.value > 0.0
		if (visible != shown) visible = shown
	}

	override fun measure(renderer: GuiRenderer) {
		super.measure(renderer)
		measuredHeight *= share.value
	}
}
