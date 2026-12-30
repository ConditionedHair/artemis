package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.MouseMotionTracker
import com.github.conditioner.artemis.platform.MouseMotionSession
import com.github.conditioner.artemis.platform.MouseMotionSample
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.InputEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.MovementPolicy
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.crash.CrashReport
import net.minecraft.util.ReportedException
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.Display

internal object Minecraft189Input : GameInput {
	private val motion = MouseMotionTracker()
	private val motionSession = MouseMotionSession()

	override val mouseX: Double
		get() = guiMouseX(Mouse.getX())

	override val mouseY: Double
		get() = guiMouseY(Mouse.getY())

	override fun pollMouseWheel(): Int = Mouse.getDWheel()

	override fun isDown(mapping: InputCodes.InputMapping): Boolean = when (mapping) {
		is InputCodes.KeyMapping -> isDown(mapping.code(InputCodes.LwjglVersion.LWJGL2))
		is InputCodes.MouseMapping -> isDown(mapping.code(InputCodes.LwjglVersion.LWJGL2) - 100)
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
		InputCodes.KeyMapping.fromCode(bindingCode(key), InputCodes.LwjglVersion.LWJGL2)

	override fun updateMovement(policy: MovementPolicy) {
		val client = Minecraft.getMinecraft() ?: return
		val player = client.thePlayer ?: return
		val movement = player.movementInput as? Minecraft189MovementInput
			?: Minecraft189MovementInput(client.gameSettings).also { player.movementInput = it }
		movement.policy = policy
	}

	override fun isDown(code: Int): Boolean = when (code) {
		in 1 until Keyboard.KEYBOARD_SIZE -> Keyboard.isCreated() && Keyboard.isKeyDown(code)
		in -100..-1 -> Mouse.isCreated() && code + 100 < Mouse.getButtonCount() && Mouse.isButtonDown(code + 100)
		else -> false
	}

	override fun keyName(code: Int): String? =
		if (code in 1 until Keyboard.KEYBOARD_SIZE) Keyboard.getKeyName(code) else null

	fun nextMouseEvent(): Boolean {
		val next = Mouse.next()
		if (next && Mouse.getEventButton() >= 0) {
			InputEvent(Mouse.getEventButton() - 100, Mouse.getEventButtonState(), false).call()
		}
		return next
	}

	fun nextKeyboardEvent(): Boolean {
		val next = Keyboard.next()
		if (next) InputEvent(Keyboard.getEventKey(), Keyboard.getEventKeyState(), Keyboard.isRepeatEvent()).call()
		return next
	}

	fun dispatchKeyEvent() {
		val key = InputCodes.KeyMapping.fromCode(Keyboard.getEventKey(), InputCodes.LwjglVersion.LWJGL2)
		if (Keyboard.getEventKeyState()) {
			KeyPressEvent(key, Keyboard.getEventCharacter(), Keyboard.isRepeatEvent()).call()
		} else {
			KeyReleaseEvent(key).call()
		}
	}

	fun handleScreenInput() {
		val screen = Minecraft.getMinecraft().currentScreen ?: return
		try {
			screen.handleInput()
		} catch (failure: Throwable) {
			throw ReportedException(CrashReport.makeCrashReport(failure, "Updating screen events"))
		}
	}

	fun recordMotion(deltaX: Double, deltaY: Double) = motion.record(deltaX, deltaY)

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

internal fun guiMouseX(rawX: Int): Double {
	val client = Minecraft.getMinecraft()
	return rawX * ScaledResolution(client).scaledWidth_double / client.displayWidth.coerceAtLeast(1)
}

internal fun guiMouseY(rawY: Int): Double {
	val client = Minecraft.getMinecraft()
	val scaledHeight = ScaledResolution(client).scaledHeight_double
	return scaledHeight - rawY * scaledHeight / client.displayHeight.coerceAtLeast(1)
}
