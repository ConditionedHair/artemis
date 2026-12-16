package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.input.InputCodes.InputMapping
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL2
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL3
import com.github.conditioner.artemis.input.InputCodes.MouseMapping
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSample
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSession
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.MovementPolicy
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import org.lwjgl.glfw.GLFW

/**
 * Shared binding codes use LWJGL2 numbering: keyboard keys positive, mouse buttons minus 100.
 * GLFW codes are converted at this boundary so labels and CPS histories match 1.8.9.
 */
internal object Minecraft12110Input : GameInput {
	private var yaw = 0.0
	private var pitch = 0.0
	private val motionSession = MouseMotionSession()
	private var movement: MovementPolicy? = null

	override val playerIdentity: Any? get() = Minecraft.getInstance().player

	override fun isDown(mapping: InputMapping): Boolean {
		val client = Minecraft.getInstance()
		if (!client.isWindowActive) return false
		val window = client.window.handle()
		return when (mapping) {
			is KeyMapping -> mapping.code(LWJGL3).let { it != 0 && GLFW.glfwGetKey(window, it) == GLFW.GLFW_PRESS }
			is MouseMapping -> GLFW.glfwGetMouseButton(window, mapping.code(LWJGL3)) == GLFW.GLFW_PRESS
			else -> false
		}
	}

	override fun bindingCode(key: Keybind): Int {
		val options = Minecraft.getInstance().options ?: return 0
		val binding = when (key) {
			Keybind.FORWARD -> options.keyUp
			Keybind.LEFT -> options.keyLeft
			Keybind.BACK -> options.keyDown
			Keybind.RIGHT -> options.keyRight
			Keybind.JUMP -> options.keyJump
			Keybind.ATTACK -> options.keyAttack
			Keybind.USE -> options.keyUse
			Keybind.SPRINT -> options.keySprint
			Keybind.SNEAK -> options.keyShift
		}
		if (binding.isUnbound) return 0
		val bound = InputConstants.getKey(binding.saveString())
		return when (bound.type) {
			InputConstants.Type.KEYSYM -> keyCode(bound.value)
			InputConstants.Type.MOUSE -> bound.value - 100
			else -> 0
		}
	}

	override fun binding(key: Keybind): InputMapping? = KeyMapping.getKeyMapping(bindingCode(key), LWJGL2)

	override fun held(code: Int): Boolean {
		val client = Minecraft.getInstance()
		val window = client.window?.handle() ?: return false
		return when (code) {
			in 1..255 -> KeyMapping.getKeyMapping(code, LWJGL2)?.code(LWJGL3)
				?.let { it > 0 && GLFW.glfwGetKey(window, it) == GLFW.GLFW_PRESS } ?: false
			in -100..-93 -> GLFW.glfwGetMouseButton(window, code + 100) == GLFW.GLFW_PRESS
			else -> false
		}
	}

	/** LWJGL2-style names (`W`, `LSHIFT`, `SPACE`), the same labels the 1.8.9 tiles show. */
	override fun keyName(code: Int): String? = KeyMapping.getKeyMapping(code, LWJGL2)?.name?.removePrefix("KEY_")

	/** KeyboardHandler.keyPress HEAD, for every key on the game window, in or out of screens. */
	fun keyPressed(glfwKey: Int, action: Int) {
		if (action != GLFW.GLFW_RELEASE) KeystrokesInput.press(keyCode(glfwKey), action == GLFW.GLFW_REPEAT)
	}

	/** MouseHandler.onButton HEAD. */
	fun buttonPressed(button: Int, action: Int) {
		if (action == GLFW.GLFW_PRESS && button in 0..7) KeystrokesInput.press(button - 100)
	}

	/**
	 * MouseHandler.turnPlayer HEAD, the only place vanilla consumes accumulated cursor deltas. GLFW's
	 * positive Y is down, which already matches Minecraft's positive (downward) pitch.
	 */
	fun recordMotion(deltaX: Double, deltaY: Double) {
		yaw += deltaX
		pitch += deltaY
	}

	override fun sampleMouseMotion(raw: Boolean): MouseMotionSample? {
		val client = Minecraft.getInstance()
		val world = client.level
		val player = client.player
		if (world == null || player == null || client.screen != null || !client.isWindowActive || !client.mouseHandler.isMouseGrabbed) {
			motionSession.reset()
			return null
		}
		val source = motionSession.source(world, player, client.user, raw)
		return if (raw) MouseMotionSample(source, yaw, pitch)
		else MouseMotionSample(source, player.yRot.toDouble(), player.xRot.toDouble())
	}

	/** Read live in KeyboardInput.tick, so a release earlier in the same tick is already applied. */
	override fun updateMovement(policy: MovementPolicy) {
		movement = policy
	}

	/** Vanilla's "Sneak: Toggle" option already owns the key; the mod only adds to "Hold". */
	fun sneakKey(down: Boolean): Boolean =
		down || (movement?.sneak == true && !Minecraft.getInstance().options.toggleCrouch().get())

	/** Vanilla's "Sprint: Toggle" option already owns the key; the mod only adds to "Hold". */
	fun sprintKey(down: Boolean): Boolean =
		down || (movement?.sprint == true && !Minecraft.getInstance().options.toggleSprint().get())

	private fun keyCode(glfwKey: Int): Int = KeyMapping.getKeyMapping(glfwKey, LWJGL3)?.code(LWJGL2) ?: 0
}
