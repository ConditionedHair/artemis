package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiTextField")
internal object GuiTextFieldInjector : Injector() {
	private const val TEXT_FIELD = "net/minecraft/client/gui/GuiTextField"

	@Modify("drawTextBox", "()V")
	fun patchDrawTextBox(method: MethodNode) {
		if (hasCallback(method, "drawFieldWell")) return
		val name = hookSymbols.method(TEXT_FIELD, "getEnableBackgroundDrawing", "()Z")
		val checks =
			method.instructions.filterIsInstance<MethodInsnNode>().filter { it.name == name && it.desc == "()Z" }
		val jump = checks.singleOrNull()?.next as? JumpInsnNode
		require(jump?.opcode == IFEQ) { "GuiTextField.drawTextBox no longer skips its background with one check" }
		method.instructions.insert(
			jump,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("drawFieldWell", "(Ljava/lang/Object;)Z"))
				add(JumpInsnNode(IFNE, checkNotNull(jump).label))
			},
		)
	}

	@JvmStatic
	fun drawFieldWell(field: Any): Boolean = Minecraft189Controls.drawFieldWell(field)
}
