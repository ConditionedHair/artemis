package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Scrolled
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme

class Scroll(private val gutter: Double = 3.0) : ComponentWithChildren<ComponentStyles>() {
	var offset = 0.0
	private var contentHeight = 0.0

	private val furthest: Double
		get() = maxOf(0.0, contentHeight - measuredHeight)

	override val clipsChildren = true

	init {
		layout = StackLayout { -offset }
		on<Scrolled> { if (scrollBy(-it.delta * STEP)) it.consume() }
	}

	override fun arrange() {
		contentHeight =
			(children.filter { it.visible }.maxOfOrNull { it.bounds.y + it.outerHeight } ?: 0.0) + styles.padding.vertical
		offset = offset.coerceIn(0.0, furthest)
		super.arrange()
	}

	private fun scrollBy(distance: Double): Boolean {
		val previous = offset
		offset = (offset + distance).coerceIn(0.0, furthest)
		arrange()
		return offset != previous
	}

	fun toTop() {
		offset = 0.0
	}

	internal fun reveal(component: Component<*>) {
		val hidden =
			when {
				component.top < top -> component.top - top
				component.bottom > bottom -> component.bottom - bottom
				else -> return
			}
		offset += hidden / worldScale
		arrange()
	}

	override fun renderAbove(renderer: GuiRenderer) {
		if (furthest <= 0.0) return
		val thumbHeight = maxOf(12.0, measuredHeight * measuredHeight / contentHeight)
		val thumbY = (measuredHeight - thumbHeight) * offset / furthest
		rectangle(renderer, measuredWidth + gutter, thumbY, 1.0, thumbHeight, colorScheme.lineStrong)
	}

	private companion object {
		const val STEP = 24.0
	}
}
