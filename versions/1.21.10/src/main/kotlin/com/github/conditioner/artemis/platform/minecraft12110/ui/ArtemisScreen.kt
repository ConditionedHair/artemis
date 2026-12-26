package com.github.conditioner.artemis.platform.minecraft12110.ui

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL3
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ScreenController
import kotlin.math.roundToInt
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import com.github.conditioner.artemis.ui.screen.Screen as ClientScreen

internal class ArtemisScreen : Screen(Component.literal("Artemis")), ClientScreenBridge {
	private var wheel = 0.0

	private fun input(action: ClientScreen.() -> Unit): Boolean {
		ScreenController.inputScreen?.action()
		return true
	}

	fun pollMouseWheel(): Int {
		val amount = (wheel * 120.0).roundToInt()
		wheel -= amount / 120.0
		return amount
	}

	override fun isPauseScreen(): Boolean = false

	override fun shouldCloseOnEsc(): Boolean = false

	override fun keyPressed(event: KeyEvent): Boolean =
		input { keyTyped(KeyMapping.fromCode(event.key(), LWJGL3), '\u0000', Minecraft12110Input.isRepeating) }

	override fun keyReleased(event: KeyEvent): Boolean = input { keyReleased(KeyMapping.fromCode(event.key(), LWJGL3)) }

	override fun charTyped(event: CharacterEvent): Boolean {
		val codepoint = event.codepoint()
		if (Character.isBmpCodePoint(codepoint) && event.isAllowedChatCharacter) {
			input { keyTyped(null, codepoint.toChar(), false) }
		}
		return true
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean =
		input { mouseClicked(event.button(), event.x(), event.y()) }

	override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean =
		input { mouseDragged(event.button(), event.x(), event.y()) }

	override fun mouseReleased(event: MouseButtonEvent): Boolean =
		input { mouseReleased(event.button(), event.x(), event.y()) }

	override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
		wheel += vertical
		return true
	}

	override fun removed() {
		ScreenController.activeScreens.asReversed().filter { it.capturesGameInput }.forEach(ScreenController::close)
	}
}
