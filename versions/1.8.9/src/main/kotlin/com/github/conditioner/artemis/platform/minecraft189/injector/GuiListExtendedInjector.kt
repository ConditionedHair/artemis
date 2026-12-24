package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiListExtended")
internal object GuiListExtendedInjector : Injector() {
	@Modify("drawSlot", "(IIIIII)V")
	fun patchDrawSlot(method: MethodNode) {
		if (hasCallback(method, "rowWidth")) return
		val width = method.callsTo(
			hookSymbols, "net/minecraft/client/gui/GuiSlot", "getListWidth", "()I",
			expected = 1, calledOn = "net/minecraft/client/gui/GuiListExtended",
		).single()
		method.instructions.insert(
			width,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ILOAD, 1))
				add(callback("rowWidth", "(ILjava/lang/Object;I)I"))
			},
		)
	}

	@JvmStatic
	fun rowWidth(width: Int, list: Any, slot: Int): Int = Minecraft189Lists.rowWidth(width, list, slot)
}
