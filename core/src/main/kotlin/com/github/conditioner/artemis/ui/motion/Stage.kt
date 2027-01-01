package com.github.conditioner.artemis.ui.motion

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.impl.Hairline

internal class Stage {
	private val cues = mutableListOf<() -> Unit>()

	fun cue(action: () -> Unit) {
		cues.add(action)
	}

	fun <C : Component<*>> settle(component: C, delayMillis: Long): C {
		val entrance = Entrance(component)
		cue { entrance.play(delayMillis) }
		return component
	}

	fun draw(line: Hairline, delayMillis: Long): Hairline {
		cue { line.draw(delayMillis) }
		return line
	}

	fun play() = cues.forEach { it() }
}
