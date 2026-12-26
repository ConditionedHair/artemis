package com.github.conditioner.artemis.ui.callback

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.input.InputCodes.KeyMapping

abstract class ComponentEvent {
	var consumed = false
		private set

	fun consume() {
		consumed = true
	}
}

class Pressed(val mouseX: Double, val mouseY: Double, val button: Int) : ComponentEvent()

class Dragged(val mouseX: Double, val mouseY: Double) : ComponentEvent()

class Released(val mouseX: Double, val mouseY: Double, val button: Int) : ComponentEvent()

class Clicked(val mouseX: Double, val mouseY: Double, val button: Int) : ComponentEvent()

class Scrolled(val delta: Double) : ComponentEvent()

class KeyPressed(val key: KeyMapping?, val character: Char, val repeated: Boolean) : ComponentEvent()

class CursorEnter : ComponentEvent()

class CursorExit : ComponentEvent()

class InputCancelled : ComponentEvent()

class Submitted : ComponentEvent()

object Updated : ComponentEvent()

class Opened : ComponentEvent()

class Closed : ComponentEvent()

internal inline fun <reified T : ComponentEvent> Component<*>.listensFor() = events.listensFor(T::class.java)
