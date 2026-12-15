package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/GuiScreen")
open class GuiScreenInjector : Injector() {
	companion object {
		@Modify(name = "handleInput")
		@JvmStatic
		fun handleInputHook(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
		}

		@Inject(
			name = "handleInput",
			at = At("INVOKE", target = "net/minecraft/client/gui/GuiScreen;handleMouseInput()V", shift = At.Shift.BEFORE),
		)
		@JvmStatic
		fun onClick() {
			ClassAccess.getAccess("org.lwjgl.input.Mouse")
		}
	}
}
