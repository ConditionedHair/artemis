package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiButton")
internal object GuiButtonInjector : Injector() {
	private const val GUI_BUTTON = "net/minecraft/client/gui/GuiButton"

	@Modify("drawButton", DRAW_BUTTON_DESC)
	fun patchDrawButton(method: MethodNode) {
		if (hasCallback(method, "drawButton")) return
		val hovered = hookSymbols.field(GUI_BUTTON, "hovered")
		val stores =
			method.instructions.filterIsInstance<FieldInsnNode>().filter { it.opcode == PUTFIELD && it.name == hovered }
		require(stores.size == 1) { "GuiButton.drawButton stores hovered ${stores.size} times, expected once" }
		val dragName = hookSymbols.method(GUI_BUTTON, "mouseDragged", DRAW_BUTTON_DESC)
		val dragDesc = hookSymbols.descriptor(DRAW_BUTTON_DESC)
		val drags =
			method.instructions.filterIsInstance<MethodInsnNode>().filter { it.name == dragName && it.desc == dragDesc }
		require(drags.size == 1 && method.instructions.indexOf(drags.single()) > method.instructions.indexOf(stores.single())) {
			"GuiButton.drawButton no longer calls mouseDragged once after storing hovered"
		}
		val vanilla = LabelNode()
		method.instructions.insert(
			stores.single(),
			InsnList().apply {
				add(callback("styled", "()Z"))
				add(JumpInsnNode(IFEQ, vanilla))
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 1))
				add(VarInsnNode(ILOAD, 2))
				add(VarInsnNode(ILOAD, 3))
				add(drags.single().clone(emptyMap()))
				add(VarInsnNode(ALOAD, 0))
				add(callback("drawButton", "(Ljava/lang/Object;)Z"))
				add(JumpInsnNode(IFEQ, vanilla))
				add(InsnNode(RETURN))
				add(vanilla)
				add(FrameNode(F_SAME, 0, null, 0, null))
			},
		)
	}

	@JvmStatic
	fun styled(): Boolean = Minecraft189Controls.styled()

	@JvmStatic
	fun drawButton(button: Any): Boolean = Minecraft189Controls.drawButton(button)
}
