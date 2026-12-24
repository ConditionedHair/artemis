package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.control.Control
import com.github.conditioner.artemis.ui.control.ControlBox
import com.github.conditioner.artemis.ui.control.ControlPainter
import com.github.conditioner.artemis.ui.control.HoldToConfirm
import com.github.conditioner.artemis.ui.render.GuiRenderer

open class StyledButton(onClick: () -> Unit) :
	Button("", {
		ArtemisClient.platform.playClick()
		onClick()
	}) {
	protected open fun control(): Control = Control.Push(text)

	override fun draw(renderer: GuiRenderer) {
		val box =
			ControlBox(
				left, top, right - left, bottom - top,
				hovered = hovered,
				focused = focused && scene?.focusShown == true,
				pressed = pressed,
				enabled = effectiveEnabled,
			)
		ControlPainter.draw(renderer, this, box, control())
	}
}

class HoldButton(private val target: () -> Any?, private val confirm: () -> Unit) : StyledButton({}) {
	override fun control(): Control = HoldToConfirm.control(this, text, hovered)

	private fun begin(held: () -> Boolean) {
		val item = target() ?: return
		ArtemisClient.platform.playClick()
		HoldToConfirm.begin(
			this, item,
			held = { effectiveEnabled && ArtemisClient.platform.window.isActive && held() },
			currentTarget = target,
			confirm = confirm,
		)
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (!super.pointerDown(button, x, y)) return false
		begin { pressed && hovered }
		return true
	}

	override fun pointerUp(button: Int, x: Double, y: Double) {
		pressed = false
	}

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		if (key != KeyMapping.KEY_ENTER && key != KeyMapping.KEY_SPACE) return false
		if (!repeat) begin { focused && scene?.isHeld(key) == true }
		return true
	}
}
