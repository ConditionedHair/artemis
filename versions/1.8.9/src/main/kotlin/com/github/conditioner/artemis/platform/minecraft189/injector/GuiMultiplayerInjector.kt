package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Deletion
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiMultiplayer")
internal object GuiMultiplayerInjector : Injector() {
	@Modify("handleMouseInput", "()V")
	fun patchHandleMouseInput(method: MethodNode) {
		if (hasCallback(method, "playClicked")) return
		method.requireInstructionFirst("GuiMultiplayer.handleMouseInput")
		method.instructions.insert(
			returnIf {
				add(VarInsnNode(ALOAD, 0))
				add(callback("playClicked", "(Ljava/lang/Object;)Z"))
			},
		)
	}

	@Modify("actionPerformed", "(Lnet/minecraft/client/gui/GuiButton;)V")
	fun patchActionPerformed(method: MethodNode) {
		if (hasCallback(method, "holdStarted")) return
		method.requireInstructionFirst("GuiMultiplayer.actionPerformed")
		method.instructions.insert(
			returnIf {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 1))
				add(callback("holdStarted", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
			},
		)
	}

	@JvmStatic
	fun holdStarted(screen: Any, button: Any): Boolean = Minecraft189Deletion.begin(screen, button)

	@JvmStatic
	fun playClicked(screen: Any): Boolean = Minecraft189Lists.playClicked(screen)
}
