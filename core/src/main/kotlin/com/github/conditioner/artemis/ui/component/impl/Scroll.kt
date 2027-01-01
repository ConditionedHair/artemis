package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Scrolled
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded

class Scroll(private val gutter: Double = 3.0) : ComponentWithChildren<ComponentStyles>() {
	private val glide = Animated(0.0, MotionToken.SCROLL)
	private val thumb = Animated(0.0, MotionToken.ARRIVE, essential = true)
	private var contentHeight = 0.0

	private val furthest: Double
		get() = maxOf(0.0, contentHeight - measuredHeight)

	private val offset: Double
		get() = glide.value.coerceIn(0.0, furthest)

	override val clipsChildren = true

	init {
		layout = StackLayout { -offset }
		on<Scrolled> { if (scrollBy(-it.delta * STEP)) it.consume() }
	}

	override fun arrange() {
		contentHeight =
			(children.filter { it.visible }.maxOfOrNull { it.bounds.y + it.outerHeight } ?: 0.0) + styles.padding.vertical
		if (glide.target > furthest) glide.snapTo(furthest)
		super.arrange()
	}

	private fun scrollBy(distance: Double): Boolean {
		val previous = glide.target
		glide.animateTo((previous + distance).coerceIn(0.0, furthest))
		return glide.target != previous
	}

	fun toTop() {
		glide.snapTo(0.0)
	}

	internal fun reveal(component: Component<*>) {
		val hidden =
			when {
				component.top < top -> component.top - top
				component.bottom > bottom -> component.bottom - bottom
				else -> return
			}
		glide.animateTo((offset + hidden / worldScale).coerceIn(0.0, furthest))
	}

	override fun renderAbove(renderer: GuiRenderer) {
		if (furthest <= 0.0) {
			thumb.snapTo(0.0)
			return
		}
		thumb.animateTo(1.0, delayMillis = Motion.delay(THUMB_DELAY_MILLIS))
		val thumbHeight = maxOf(12.0, measuredHeight * measuredHeight / contentHeight)
		val thumbY = (measuredHeight - thumbHeight) * offset / furthest
		rectangle(renderer, measuredWidth + gutter, thumbY, 1.0, thumbHeight, colorScheme.lineStrong.faded(thumb.value))
	}

	private companion object {
		const val STEP = 24.0
		const val THUMB_DELAY_MILLIS = 160L
	}
}
