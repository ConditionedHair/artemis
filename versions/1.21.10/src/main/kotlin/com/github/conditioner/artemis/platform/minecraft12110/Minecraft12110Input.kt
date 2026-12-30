package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.minecraft12110.ui.ArtemisScreen
import com.github.conditioner.artemis.platform.MouseMotionTracker
import com.github.conditioner.artemis.platform.MouseMotionSession
import com.github.conditioner.artemis.platform.MouseMotionSample
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.InputEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes.InputMapping
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL2
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL3
import com.github.conditioner.artemis.input.InputCodes.MouseMapping
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.MovementPolicy
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import org.lwjgl.glfw.GLFW

internal object Minecraft12110Input : GameInput {
	private val motion = MouseMotionTracker()
	private val motionSession = MouseMotionSession()
	private var movement: MovementPolicy? = null

	override val mouseX: Double
		get() = Minecraft.getInstance().let { it.mouseHandler.getScaledXPos(it.window) }

	override val mouseY: Double
		get() = Minecraft.getInstance().let { it.mouseHandler.getScaledYPos(it.window) }

	override fun pollMouseWheel(): Int = (Minecraft.getInstance().screen as? ArtemisScreen)?.pollMouseWheel() ?: 0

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

	override fun binding(key: Keybind): InputMapping? = KeyMapping.fromCode(bindingCode(key), LWJGL2)

	override fun isDown(code: Int): Boolean {
		val client = Minecraft.getInstance()
		val window = client.window.handle()
		return when (code) {
			in 1..255 -> KeyMapping.fromCode(code, LWJGL2)?.code(LWJGL3)
				?.let { it > 0 && GLFW.glfwGetKey(window, it) == GLFW.GLFW_PRESS } ?: false
			in -100..-93 -> GLFW.glfwGetMouseButton(window, code + 100) == GLFW.GLFW_PRESS
			else -> false
		}
	}

	override fun keyName(code: Int): String? = KeyMapping.fromCode(code, LWJGL2)?.name?.removePrefix("KEY_")

	var isRepeating = false
		private set

	private fun keyPressed(glfwKey: Int, action: Int) {
		isRepeating = action == GLFW.GLFW_REPEAT
		InputEvent(keyCode(glfwKey), action != GLFW.GLFW_RELEASE, isRepeating).call()
	}

	fun dispatchKeyEvent(window: Long, glfwKey: Int, action: Int) {
		val game = Minecraft.getInstance()
		if (window != game.window.handle()) return
		keyPressed(glfwKey, action)
		if (game.player == null || game.screen != null || game.overlay != null) return
		val mapping = KeyMapping.fromCode(glfwKey, LWJGL3)
		when (action) {
			GLFW.GLFW_PRESS, GLFW.GLFW_REPEAT -> KeyPressEvent(mapping, '\u0000', action == GLFW.GLFW_REPEAT).call()
			GLFW.GLFW_RELEASE -> KeyReleaseEvent(mapping).call()
		}
	}

	fun dispatchButtonEvent(window: Long, button: Int, action: Int) {
		if (window == Minecraft.getInstance().window.handle()) buttonPressed(button, action)
	}

	private fun buttonPressed(button: Int, action: Int) {
		if (button in 0..7) InputEvent(button - 100, action == GLFW.GLFW_PRESS, false).call()
	}

	fun recordMotion(deltaX: Double, deltaY: Double) = motion.record(deltaX, deltaY)

	override fun sampleMouseMotion(raw: Boolean): MouseMotionSample? {
		val client = Minecraft.getInstance()
		val world = client.level
		val player = client.player
		if (world == null || player == null || client.screen != null || !client.isWindowActive || !client.mouseHandler.isMouseGrabbed) {
			motionSession.reset()
			return null
		}
		val source = motionSession.source(world, player, client.user, raw)
		return if (raw) motion.sample(source)
		else MouseMotionSample(source, player.yRot.toDouble(), player.xRot.toDouble())
	}

	override fun updateMovement(policy: MovementPolicy) {
		movement = policy
	}

	fun sneakKey(down: Boolean): Boolean =
		down || (movement?.sneak == true && !Minecraft.getInstance().options.toggleCrouch().get())

	fun sprintKey(down: Boolean): Boolean =
		down || (movement?.sprint == true && !Minecraft.getInstance().options.toggleSprint().get())

	private fun keyCode(glfwKey: Int): Int = KeyMapping.fromCode(glfwKey, LWJGL3)?.code(LWJGL2) ?: 0
}
