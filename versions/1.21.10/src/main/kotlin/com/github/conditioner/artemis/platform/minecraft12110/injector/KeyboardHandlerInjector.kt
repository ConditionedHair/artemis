package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Deletion
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import net.minecraft.client.Minecraft
import net.minecraft.client.input.KeyEvent
import org.lwjgl.glfw.GLFW

@Hook("net/minecraft/client/KeyboardHandler")
internal object KeyboardHandlerInjector : Injector() {
	@JvmStatic
	@Inject("keyPress", "(JILnet/minecraft/client/input/KeyEvent;)V", At("HEAD"), Effect.SKIP)
	fun dropsRepeat(handler: Any, window: Long, action: Int, event: Any): Boolean = Minecraft12110Deletion.dropsRepeat((event as KeyEvent).key, action)

	@JvmStatic
	@Inject("keyPress", "(JILnet/minecraft/client/input/KeyEvent;)V", At("HEAD"))
	fun keyPress(handler: Any, window: Long, action: Int, event: Any) {
		val game = Minecraft.getInstance()
		if (window != game.window.handle()) return
		val key = (event as KeyEvent).key
		Minecraft12110Input.keyPressed(key, action)
		if (game.player == null || game.screen != null || game.overlay != null) return
		val mapping = InputCodes.KeyMapping.fromCode(key, InputCodes.LwjglVersion.LWJGL3)
		when (action) {
			GLFW.GLFW_PRESS, GLFW.GLFW_REPEAT -> KeyPressEvent(mapping, '\u0000', action == GLFW.GLFW_REPEAT).call()
			GLFW.GLFW_RELEASE -> KeyReleaseEvent(mapping).call()
		}
	}
}
