package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.game.CloseGameEvent
import com.github.conditioner.artemis.event.game.StartGameEvent
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.platform.minecraft189.input.MouseEventDispatcher
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("ave")
open class ClientLifecycleTransformer : ClassTransformer() {
    companion object {
        private val previousButtonStates = BooleanArray(15)
        private var prevX = 0
        private var prevY = 0

        @Patch(name = "am")
        @JvmStatic
        fun transformStartGame(method: MethodNode) {
            for (instruction in method.instructions.toArray()) {
                if (instruction.opcode == Opcodes.RETURN) {
                    method.instructions.insertBefore(instruction, hookCall("callStartGameEvent"))
                }
            }
        }

        @JvmStatic
        fun callStartGameEvent() {
            ArtemisClient.events.post(StartGameEvent())
        }

        @Patch(name = "s")
        @JvmStatic
        fun transformRunTick(method: MethodNode) {
            for (instruction in method.instructions.toArray()) {
                if (instruction.opcode == Opcodes.RETURN) {
                    method.instructions.insertBefore(instruction, hookCall("callTickEvent"))
                }
            }
            for (instruction in method.instructions.toArray()) {
                if (instruction is MethodInsnNode && instruction.name == "getEventButton") {
                    method.instructions.insertBefore(instruction, hookCall("onClick"))
                }
            }
        }

        @JvmStatic
        fun callTickEvent() {
            ArtemisClient.events.post(TickEvent())
            val mouse = ClassAccess.getAccess("org.lwjgl.input.Mouse")!!
            for (button in previousButtonStates.indices) {
                val pressed =
                    mouse
                        .getMethod("isButtonDown", Int::class.javaPrimitiveType!!)!!
                        .invoke(null, button) as Boolean
                if (pressed != previousButtonStates[button]) {
                    MouseEventDispatcher.handleMouse(button, pressed)
                    previousButtonStates[button] = pressed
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

        @Patch(name = "Z")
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
                ArtemisClient.events.post(KeyPressEvent(key, character, repeated))
            } else {
                ArtemisClient.events.post(KeyReleaseEvent(key))
            }
        }

        @Patch(name = "g")
        @JvmStatic
        fun transformShutdownMinecraftApplet(method: MethodNode) {
            method.instructions.insert(hookCall("callCloseGameEvent"))
        }

        @JvmStatic
        fun callCloseGameEvent() {
            ArtemisClient.events.post(CloseGameEvent())
        }

        private fun hookCall(name: String): MethodInsnNode =
            MethodInsnNode(
                Opcodes.INVOKESTATIC,
                ClientLifecycleTransformer::class.java.name.replace('.', '/'),
                name,
                "()V",
                false,
            )
    }
}
