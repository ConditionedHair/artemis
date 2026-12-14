package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.CloseGameEvent
import com.github.conditioner.artemis.event.impl.game.StartGameEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import com.github.conditioner.artemis.platform.minecraft189.input.MouseEventDispatcher
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/Minecraft")
open class ClientLifecycleTransformer : ClassTransformer() {
	companion object {
		private val previousButtonStates = BooleanArray(15)
		private var prevX = 0
		private var prevY = 0

		@Patch(name = "startGame")
		@JvmStatic
		fun transformStartGame(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(it, hookCall("callStartGameEvent"))
			}
		}

		@JvmStatic
		fun callStartGameEvent() {
			StartGameEvent().call()
		}

		@Patch(name = "runTick")
		@JvmStatic
		fun transformRunTick(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
			method.instructions
				.filter { it.opcode == Opcodes.RETURN }
				.forEach {
					method.instructions.insertBefore(it, hookCall("callTickEvent"))
				}
			method.instructions
				.filter { it is MethodInsnNode && it.name == "getEventButton" }
				.forEach {
					method.instructions.insertBefore(it, hookCall("onClick"))
				}
		}

		@Patch(name = "rightClickMouse")
		@JvmStatic
		fun transformRightClickMouse(method: MethodNode) {
			method.instructions.insert(hookCall("onUse"))
		}

		@JvmStatic
		fun onUse() {
			Minecraft189EnderChestTracker.onUse()
		}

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
					MouseEventDispatcher.handleMouse(it, pressed)
					previousButtonStates[it] = pressed
				}
			}
			val mouseX = mouse.getMethod("getX")!!.invoke(null) as Int
			val mouseY = mouse.getMethod("getY")!!.invoke(null) as Int
			if (mouseX != prevX || mouseY != prevY) {
				prevX = mouseX
				prevY = mouseY
				MouseEventDispatcher.handleMouse(-1, false)
			}
		}

		@JvmStatic
		fun onClick() {
			ClassAccess.getAccess("org.lwjgl.input.Mouse")
		}

		@Patch(name = "dispatchKeypresses")
		@JvmStatic
		fun dispatchKeypressesHook(method: MethodNode) {
			method.instructions.insert(hookCall("onKeyPress"))
		}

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

		@Patch(name = "shutdownMinecraftApplet")
		@JvmStatic
		fun transformShutdownMinecraftApplet(method: MethodNode) {
			method.instructions.insert(hookCall("callCloseGameEvent"))
		}

		@JvmStatic
		fun callCloseGameEvent() {
			CloseGameEvent().call()
		}

		private fun hookCall(name: String): MethodInsnNode =
			MethodInsnNode(
				Opcodes.INVOKESTATIC,
				Type.getInternalName(ClientLifecycleTransformer::class.java),
				name,
				"()V",
				false,
			)
	}
}
