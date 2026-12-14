package com.github.conditioner.artemis.platform.minecraft189.injector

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
import com.github.conditioner.artemis.injection.inject.At
import com.github.conditioner.artemis.injection.inject.Inject
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import com.github.conditioner.artemis.input.MouseEventDispatcher
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/Minecraft")
open class MinecraftInjector : Injector() {
	companion object {
		private val previousButtonStates = BooleanArray(15)
		private var prevX = 0
		private var prevY = 0

		@Inject(name = "startGame", at = At("RETURN"))
		@JvmStatic
		fun callStartGameEvent() {
			StartGameEvent().call()
		}

		@Modify(name = "runTick")
		@JvmStatic
		fun transformRunTick(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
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
}
