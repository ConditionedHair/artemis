package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.component.ChangeListeners
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GuiRenderer

class Choice<T>(
	private val options: List<T>,
	var value: T,
	private val label: (T) -> String = { it.toString() },
) : Button() {
	private val changes = ChangeListeners<T>()

	init {
		on<Clicked> { if (options.isNotEmpty()) choose(options[(options.indexOf(value) + 1) % options.size]) }
	}

	fun onChange(listener: (T) -> Unit) = changes.add(listener)

	private fun choose(next: T) {
		if (next == value) return
		value = next
		changes.notify(next)
	}

	override fun caption() = "${label(value)}  >"

	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(maxOf(90.0, (options.maxOfOrNull { renderer.stringWidth(label(it)) } ?: 0) + 24.0), 24.0)
}
