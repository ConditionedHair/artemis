package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiControls")
internal object GuiControlsInjector : Injector() {
	@Modify("drawScreen", "(IIF)V")
	fun patchDrawScreen(method: MethodNode) {
		if (hasCallback(method, "drawPendingTooltip")) return
		val end = method.instructions.filter { it.opcode == RETURN }
		require(end.size == 1) { "GuiControls.drawScreen returns ${end.size} times, expected once" }
		method.instructions.insertBefore(
			end.single(),
			InsnList().apply {
				add(VarInsnNode(ILOAD, 1))
				add(VarInsnNode(ILOAD, 2))
				add(callback("drawPendingTooltip", "(II)V"))
			},
		)
	}

	@JvmStatic
	fun drawPendingTooltip(mouseX: Int, mouseY: Int) = Minecraft189Controls.drawPendingTooltip(mouseX, mouseY)
}
