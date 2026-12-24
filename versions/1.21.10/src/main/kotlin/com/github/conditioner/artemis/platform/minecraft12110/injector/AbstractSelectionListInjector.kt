package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/AbstractSelectionList")
internal object AbstractSelectionListInjector : Injector() {
	@Modify("renderItem", "(Lnet/minecraft/client/gui/GuiGraphics;IIFL$SELECTION_ENTRY;)V")
	fun patchRenderItem(method: MethodNode) {
		if (hasCallback(method, "drawPlay")) return
		val content = method.callsTo(hookSymbols, SELECTION_ENTRY, "renderContent", RENDER_CONTENT_DESC, expected = 1).single()
		method.instructions.insert(
			content,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 1))
				add(VarInsnNode(ILOAD, 2))
				add(VarInsnNode(ILOAD, 3))
				add(VarInsnNode(ALOAD, 5))
				add(callback("drawPlay", "($ANY${ANY}II$ANY)V"))
			},
		)
	}

	@JvmStatic
	@Inject("renderSelection", "(Lnet/minecraft/client/gui/GuiGraphics;L$SELECTION_ENTRY;I)V", At("HEAD"), Effect.SKIP)
	fun drawSelection(list: Any, graphics: Any, entry: Any, color: Int): Boolean =
		Minecraft12110Lists.drawSelection(graphics, entry, color)

	@JvmStatic
	fun drawPlay(list: Any, graphics: Any, mouseX: Int, mouseY: Int, entry: Any) =
		Minecraft12110Lists.drawPlay(list, graphics, mouseX, mouseY, entry)
}
