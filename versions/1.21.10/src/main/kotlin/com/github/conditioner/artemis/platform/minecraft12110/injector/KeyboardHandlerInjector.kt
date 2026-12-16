package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.impl.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import net.minecraft.client.Minecraft
import net.minecraft.client.input.KeyEvent
import org.lwjgl.glfw.GLFW
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/KeyboardHandler")
internal object KeyboardHandlerInjector : Injector() {
	@Modify("keyPress", "(JILnet/minecraft/client/input/KeyEvent;)V")
	fun patchKeyPress(method: MethodNode) {
		// At some returns vanilla has repurposed the argument slots.
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(LLOAD, 1))
			add(VarInsnNode(ILOAD, 3))
			add(VarInsnNode(ALOAD, 4))
			add(callback("keyPress", "(JILjava/lang/Object;)V"))
		})
	}

	@JvmStatic
	fun keyPress(window: Long, action: Int, event: Any) {
		val game = Minecraft.getInstance()
		if (window != game.window.handle()) return
		val key = (event as KeyEvent).key
		Minecraft12110Input.keyPressed(key, action)
		// Like 1.8.9's dispatchKeypresses: in-world keys only; open screens get keys from vanilla.
		if (game.player == null || game.screen != null || game.overlay != null) return
		val mapping = InputCodes.KeyMapping.getKeyMapping(key, InputCodes.LwjglVersion.LWJGL3)
		when (action) {
			GLFW.GLFW_PRESS, GLFW.GLFW_REPEAT -> KeyPressEvent(mapping, '\u0000', action == GLFW.GLFW_REPEAT).call()
			GLFW.GLFW_RELEASE -> KeyReleaseEvent(mapping).call()
		}
	}
}
