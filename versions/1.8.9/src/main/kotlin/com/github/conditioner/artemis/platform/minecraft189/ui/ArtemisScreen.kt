package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.guiMouseX
import com.github.conditioner.artemis.platform.minecraft189.guiMouseY
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ScreenController
import net.minecraft.client.gui.GuiScreen
import org.lwjgl.input.Mouse

internal class ArtemisScreen : GuiScreen(), ClientScreenBridge {
	private var heldButton: Int? = null

	override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
	}

	override fun keyTyped(character: Char, keyCode: Int) {
	}

	override fun handleMouseInput() {
		val screen = ScreenController.inputScreen
		val x = guiMouseX(Mouse.getEventX())
		val y = guiMouseY(Mouse.getEventY())
		val button = Mouse.getEventButton()
		when {
			button >= 0 && Mouse.getEventButtonState() -> {
				heldButton = button
				screen?.mouseClicked(button, x, y)
			}
			button >= 0 -> {
				heldButton = null
				screen?.mouseReleased(button, x, y)
			}
			Mouse.getEventDX() != 0 || Mouse.getEventDY() != 0 ->
				heldButton?.let { screen?.mouseDragged(it, x, y) }
		}
	}
}
