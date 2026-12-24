package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import java.awt.Color

abstract class Screen protected constructor(val capturesGameInput: Boolean) :
	ElementGroup(0.0, 0.0, 1.0, 1.0, Color.WHITE) {
		open fun init() {}

		abstract fun renderScreen()

		open fun exit() {}

		override fun addChild(child: DrawableElement) {
			child.attach(null)
			super.addChild(child)
		}

		open fun preRender() = clearChildren()

		open fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {}

		open fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {}

		open fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {}

		open fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {}

		open fun keyReleased(key: InputCodes.KeyMapping?) {}
	}
