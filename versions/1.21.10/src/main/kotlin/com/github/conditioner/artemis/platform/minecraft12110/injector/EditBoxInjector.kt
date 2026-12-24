package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/EditBox")
internal object EditBoxInjector : Injector() {
	private const val EDIT_BOX = "net/minecraft/client/gui/components/EditBox"

	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "drawFieldWell")) return
		val jump = method.callsTo(hookSymbols, EDIT_BOX, "isBordered", "()Z").singleOrNull()?.next as? JumpInsnNode
		check(jump?.opcode == IFEQ) { "EditBox.renderWidget no longer skips its background with one check" }
		method.instructions.insert(jump, InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(callback("drawFieldWell", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
			add(JumpInsnNode(IFNE, checkNotNull(jump).label))
		})
	}

	@JvmStatic
	fun drawFieldWell(widget: Any, graphics: Any): Boolean = Minecraft12110Controls.drawFieldWell(widget, graphics)
}
