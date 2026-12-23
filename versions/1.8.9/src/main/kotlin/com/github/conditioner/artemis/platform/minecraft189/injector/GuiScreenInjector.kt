package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/GuiScreen")
internal object GuiScreenInjector : Injector() {
	@Modify("handleInput", "()V")
	fun patchHandleInput(method: MethodNode) {
		method.redirectInputPolling()
	}
}
