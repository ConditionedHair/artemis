package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EnderChestTracker
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen")
internal object AbstractContainerScreenInjector : Injector() {
	@Modify("removed", "()V")
	fun patchRemoved(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("containerClosed", "(Ljava/lang/Object;)V"))
		})
	}

	/** HEAD: the screen still owns its final menu. */
	@JvmStatic
	fun containerClosed(screen: Any) = Minecraft12110EnderChestTracker.onClose(screen)
}
