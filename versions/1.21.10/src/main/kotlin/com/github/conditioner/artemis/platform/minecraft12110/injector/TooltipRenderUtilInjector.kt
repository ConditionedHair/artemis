package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil")
internal object TooltipRenderUtilInjector : Injector() {
	@Modify("renderTooltipBackground", "(Lnet/minecraft/client/gui/GuiGraphics;IIIILnet/minecraft/resources/ResourceLocation;)V")
	fun patchRenderTooltipBackground(method: MethodNode) {
		if (hasCallback(method, "drawTooltip")) return
		method.requireInstructionFirst()
		method.instructions.insert(
			returnIf {
				add(VarInsnNode(ALOAD, 0))
				(1..4).forEach { add(VarInsnNode(ILOAD, it)) }
				add(VarInsnNode(ALOAD, 5))
				add(callback("drawTooltip", "(${ANY}IIII$ANY)Z"))
			},
		)
	}

	@JvmStatic
	fun drawTooltip(graphics: Any, x: Int, y: Int, width: Int, height: Int, style: Any?): Boolean =
		style == null && Minecraft12110Lists.drawTooltip(graphics, x, y, width, height)
}
