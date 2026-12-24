package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Scene

abstract class RetainedScreen(capturesGameInput: Boolean = true) : Screen(capturesGameInput) {
	protected val root = Box()
	protected val scene = Scene(root)
	private var built = false
	var hosted = false

	private val receivesInput: Boolean
		get() = capturesGameInput && (hosted || ScreenController.inputScreen === this)

	protected abstract fun buildContent()

	protected open fun updateContent(width: Double, height: Double) {}

	protected open fun afterRender() {}

	open fun opened() {}

	fun isHeld(key: InputCodes.KeyMapping): Boolean = scene.isHeld(key)

	final override fun preRender() {}

	final override fun renderScreen() {
		if (!built) {
			buildContent()
			built = true
		}
		val platform = ArtemisClient.platform
		root.width = platform.scaledWidth
		root.height = platform.scaledHeight
		updateContent(root.width, root.height)
		scene.render(ScreenController.renderer)
		afterRender()
		if (receivesInput) {
			scene.pointerMove(ArtemisClient.platform.input.mouseX, ArtemisClient.platform.input.mouseY)
			val wheel = ArtemisClient.platform.input.pollMouseWheel()
			if (wheel != 0) scene.scroll(wheel / 120.0, ArtemisClient.platform.input.mouseX, ArtemisClient.platform.input.mouseY)
		}
	}

	final override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
		scene.pointerDown(button, mouseX, mouseY)
	}

	final override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
		if (button == 0) scene.pointerDrag(mouseX, mouseY)
	}

	final override fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {
		scene.pointerUp(button, mouseX, mouseY)
	}

	fun cancelInteraction() {
		scene.cancelInput()
	}

	final override fun keyReleased(key: InputCodes.KeyMapping?) = scene.keyReleased(key)

	override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
		if (
			!scene.keyTyped(key, character, repeatEvent) && key == InputCodes.KeyMapping.KEY_ESCAPE
		) {
			ScreenController.close(this)
		}
	}
}
