package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Deletion
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/components/Button")
internal object ButtonInjector : Injector() {
	@Modify("onPress", "(Lnet/minecraft/client/input/InputWithModifiers;)V")
	fun patchOnPress(method: MethodNode) {
		if (hasCallback(method, "holdStarted")) return
		method.drawFirst(callback("holdStarted", "($ANY$ANY)Z"))
	}

	@JvmStatic
	fun holdStarted(button: Any, input: Any): Boolean = Minecraft12110Deletion.begin(button, input)
}
