package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.input.InputCodes

/** Receives GUI-space pointer coordinates and mapped keyboard events. */
interface InteractiveElement {
    fun mouseClicked(button: Int, mouseX: Double, mouseY: Double)

    fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {}

    fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {}

    fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {}
}
