package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiScreen")
internal object GuiScreenInjector : Injector() {
	@Modify("handleInput", "()V")
	fun patchHandleInput(method: MethodNode) {
		method.redirectInputPolling()
	}

	@Modify("drawHoveringText", "(Ljava/util/List;II)V")
	fun patchDrawHoveringText(method: MethodNode) {
		if (hasCallback(method, "drawTooltip")) return
		method.requireInstructionFirst("GuiScreen.drawHoveringText")
		method.instructions.insert(
			returnIf {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 1))
				add(VarInsnNode(ILOAD, 2))
				add(VarInsnNode(ILOAD, 3))
				add(callback("drawTooltip", "(Ljava/lang/Object;Ljava/lang/Object;II)Z"))
			},
		)
	}

	@JvmStatic
	fun drawTooltip(screen: Any, lines: Any, mouseX: Int, mouseY: Int): Boolean =
		Minecraft189Lists.drawTooltip(screen, lines, mouseX, mouseY)
}
