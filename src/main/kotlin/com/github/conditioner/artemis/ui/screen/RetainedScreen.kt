package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.game.DisplayAccess
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Scene

/** Builds once; subsequent frames update, lay out and draw the same elements. */
abstract class RetainedScreen(capturesGameInput: Boolean = true) : Screen(capturesGameInput) {
    protected val root = Box()
    protected val scene = Scene(root)
    private var built = false

    protected abstract fun buildContent()

    protected open fun updateContent(width: Double, height: Double) {}

    protected open fun afterRender() {}

    final override fun preRender() {}

    final override fun renderScreen() {
        if (!built) {
            buildContent()
            built = true
        }
        root.width = DisplayAccess.scaledWidth
        root.height = DisplayAccess.scaledHeight
        updateContent(root.width, root.height)
        scene.render(ScreenController.renderer)
        afterRender()
        if (capturesGameInput && ScreenController.inputScreen === this) {
            scene.pointerMove(InputState.mouseX, InputState.mouseY)
            val wheel = InputState.pollMouseWheel()
            if (wheel != 0) scene.scroll(wheel / 120.0, InputState.mouseX, InputState.mouseY)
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

    internal fun cancelInteraction() {
        scene.cancelInput()
    }

    override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
        if (
            !scene.keyTyped(key, character, repeatEvent) && key == InputCodes.KeyMapping.KEY_ESCAPE
        ) {
            ScreenController.close(this)
        }
    }
}
