package com.github.conditioner.artemis.platform.minecraft12110.ui

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL3
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ScreenController
import kotlin.math.roundToInt
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

/** The shared screen stack draws in the GUI render hook; this host captures vanilla input. */
internal class ArtemisScreen : Screen(Component.literal("Artemis")), ClientScreenBridge {
	private var wheel = 0.0
	private val pressedKeys = mutableSetOf<Int>()

	fun pollMouseWheel(): Int {
		val amount = (wheel * 120.0).roundToInt()
		wheel -= amount / 120.0
		return amount
	}

	override fun isPauseScreen(): Boolean = false

	override fun shouldCloseOnEsc(): Boolean = false

	override fun keyPressed(event: KeyEvent): Boolean {
		val key = event.key()
		val repeat = !pressedKeys.add(key)
		ScreenController.inputScreen?.keyTyped(KeyMapping.getKeyMapping(key, LWJGL3), '\u0000', repeat)
		return true
	}

	override fun keyReleased(event: KeyEvent): Boolean {
		pressedKeys.remove(event.key())
		return true
	}

	override fun charTyped(event: CharacterEvent): Boolean {
		val codepoint = event.codepoint()
		if (Character.isBmpCodePoint(codepoint) && event.isAllowedChatCharacter) {
			ScreenController.inputScreen?.keyTyped(null, codepoint.toChar(), false)
		}
		return true
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
		ScreenController.inputScreen?.mouseClicked(event.button(), event.x(), event.y())
		return true
	}

	override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
		ScreenController.inputScreen?.mouseDragged(event.button(), event.x(), event.y())
		return true
	}

	override fun mouseReleased(event: MouseButtonEvent): Boolean {
		ScreenController.inputScreen?.mouseReleased(event.button(), event.x(), event.y())
		return true
	}

	override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
		wheel += vertical
		return true
	}

	override fun removed() {
		// A disconnect or another vanilla screen can replace the native host mid-interaction.
		ScreenController.activeScreens.asReversed().filter { it.capturesGameInput }.forEach(ScreenController::close)
	}
}
