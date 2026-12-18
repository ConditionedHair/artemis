package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputGeneration
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSample
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSession
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionTracker
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.MovementPolicy
import net.minecraft.client.Minecraft
import net.minecraft.util.MouseHelper
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.Display

object Minecraft189Input : GameInput {
	private val motion = MouseMotionTracker()
	private val motionSession = MouseMotionSession()

	override val playerIdentity: Any?
		get() = Minecraft.getMinecraft()?.thePlayer

	override fun isDown(mapping: InputCodes.InputMapping): Boolean = when (mapping) {
		is InputCodes.KeyMapping -> held(mapping.code(InputCodes.LwjglVersion.LWJGL2))
		is InputCodes.MouseMapping -> held(mapping.code(InputCodes.LwjglVersion.LWJGL2) - 100)
		else -> false
	}

	override fun bindingCode(key: Keybind): Int {
		val settings = Minecraft.getMinecraft()?.gameSettings ?: return 0
		return when (key) {
			Keybind.FORWARD -> settings.keyBindForward
			Keybind.LEFT -> settings.keyBindLeft
			Keybind.BACK -> settings.keyBindBack
			Keybind.RIGHT -> settings.keyBindRight
			Keybind.JUMP -> settings.keyBindJump
			Keybind.ATTACK -> settings.keyBindAttack
			Keybind.USE -> settings.keyBindUseItem
			Keybind.SPRINT -> settings.keyBindSprint
			Keybind.SNEAK -> settings.keyBindSneak
		}.keyCode
	}

	override fun binding(key: Keybind): InputCodes.InputMapping? =
		InputCodes.KeyMapping.getKeyMapping(bindingCode(key), InputCodes.LwjglVersion.LWJGL2)

	override fun updateMovement(policy: MovementPolicy) {
		val client = Minecraft.getMinecraft() ?: return
		val player = client.thePlayer ?: return
		val movement = player.movementInput as? Minecraft189MovementInput
			?: Minecraft189MovementInput(client.gameSettings).also { player.movementInput = it }
		movement.policy = policy
	}

	override fun held(code: Int): Boolean = when (code) {
		in 1 until Keyboard.KEYBOARD_SIZE -> Keyboard.isCreated() && Keyboard.isKeyDown(code)
		in -100..-1 -> Mouse.isCreated() && code + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(code + 100)
		else -> false
	}

	override fun keyName(code: Int): String? =
		if (code in 1 until Keyboard.KEYBOARD_SIZE) Keyboard.getKeyName(code) else null

	override fun nextMouseEvent(): Boolean {
		val next = Mouse.next()
		if (next && Mouse.getEventButton() >= 0) InputGeneration.bump()
		if (next && Mouse.getEventButtonState()) {
			val button = Mouse.getEventButton()
			if (button >= 0) KeystrokesInput.press(button - 100)
		}
		return next
	}

	override fun nextKeyboardEvent(): Boolean {
		val next = Keyboard.next()
		if (next && Keyboard.getEventKey() != Keyboard.KEY_NONE && !Keyboard.isRepeatEvent()) InputGeneration.bump()
		if (next && Keyboard.getEventKeyState()) {
			KeystrokesInput.press(Keyboard.getEventKey(), Keyboard.isRepeatEvent())
		}
		return next
	}

	override fun captureMouseMotion(helper: Any) {
		val mouse = helper as MouseHelper
		motion.record(mouse.deltaX, mouse.deltaY)
	}

	override fun sampleMouseMotion(raw: Boolean): MouseMotionSample? {
		val client = Minecraft.getMinecraft()
		val world = client?.theWorld
		val player = client?.thePlayer
		if (
			world == null || player == null || client.currentScreen != null ||
			!client.inGameHasFocus || !Display.isCreated() || !Display.isActive()
		) {
			motionSession.reset()
			return null
		}
		val source = motionSession.source(world, player, client.session, raw)
		return if (raw) motion.sample(source)
		else MouseMotionSample(source, player.rotationYaw.toDouble(), player.rotationPitch.toDouble())
	}
}
