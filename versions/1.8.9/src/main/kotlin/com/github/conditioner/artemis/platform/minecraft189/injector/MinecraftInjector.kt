package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.CloseGameEvent
import com.github.conditioner.artemis.event.impl.game.StartGameEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import com.github.conditioner.artemis.input.MouseEventDispatcher
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	private val previousButtonStates = BooleanArray(15)
	private var prevX = 0
	private var prevY = 0

	/** Initializes Artemis on the game thread before anything else in the client runs. */
	@Inject(name = "run", at = At("HEAD"))
	@JvmStatic
	fun initializeClient() {
		ArtemisClient.initialize("1.8.9", clientMappings)
	}

	@Inject(name = "startGame", at = At("RETURN"))
	@JvmStatic
	fun callStartGameEvent() {
		StartGameEvent().call()
	}

	@Modify(name = "runTick")
	@JvmStatic
	fun transformRunTick(method: MethodNode) {
		method.redirectInputPolling()
	}

	@Inject(name = "rightClickMouse", at = At("HEAD"))
	@JvmStatic
	fun onUse() {
		Minecraft189EnderChestTracker.onUse()
	}

	@Inject(name = "runTick", at = At("RETURN"))
	@JvmStatic
	fun callTickEvent() {
		TickEvent().call()
		val mouse = ClassAccess.getAccess("org.lwjgl.input.Mouse")!!
		previousButtonStates.indices.forEach {
			val pressed =
				mouse
					.getMethod("isButtonDown", Int::class.javaPrimitiveType!!)!!
					.invoke(null, it) as Boolean
			if (pressed != previousButtonStates[it]) {
				MouseEventDispatcher.buttonChanged(it, pressed)
				previousButtonStates[it] = pressed
			}
		}
		val mouseX = mouse.getMethod("getX")!!.invoke(null) as Int
		val mouseY = mouse.getMethod("getY")!!.invoke(null) as Int
		if (mouseX != prevX || mouseY != prevY) {
			prevX = mouseX
			prevY = mouseY
			MouseEventDispatcher.moved()
		}
	}

	@Inject(name = "runTick", at = At("INVOKE", target = "org/lwjgl/input/Mouse;getEventButton()I", shift = At.Shift.BEFORE))
	@JvmStatic
	fun onClick() {
		ClassAccess.getAccess("org.lwjgl.input.Mouse")
	}

	@Inject(name = "dispatchKeypresses", at = At("HEAD"))
	@JvmStatic
	fun onKeyPress() {
		val keyboard = ClassAccess.getAccess("org.lwjgl.input.Keyboard")!!
		val pressed = keyboard.getMethod("getEventKeyState")!!.invoke(null) as Boolean
		val keyCode = keyboard.getMethod("getEventKey")!!.invoke(null) as Int
		val key = InputCodes.KeyMapping.getKeyMapping(keyCode, InputCodes.LwjglVersion.LWJGL2)
		if (pressed) {
			val character = keyboard.getMethod("getEventCharacter")!!.invoke(null) as Char
			val repeated = keyboard.getMethod("isRepeatEvent")!!.invoke(null) as Boolean
			KeyPressEvent(key, character, repeated).call()
		} else {
			KeyReleaseEvent(key).call()
		}
	}

	@Inject(name = "shutdownMinecraftApplet", at = At("HEAD"))
	@JvmStatic
	fun callCloseGameEvent() {
		CloseGameEvent().call()
	}
}

/** Observe each consumed raw input event once without changing existing UI event delivery. */
internal fun MethodNode.redirectInputPolling() {
	instructions
		.filterIsInstance<MethodInsnNode>()
		.filter { it.opcode == INVOKESTATIC && it.name == "next" && it.desc == "()Z" }
		.forEach {
			it.name = when (it.owner) {
				"org/lwjgl/input/Mouse" -> "nextMouseEvent"
				"org/lwjgl/input/Keyboard" -> "nextKeyboardEvent"
				else -> return@forEach
			}
			it.owner = Type.getInternalName(KeystrokesInput::class.java)
		}
}
