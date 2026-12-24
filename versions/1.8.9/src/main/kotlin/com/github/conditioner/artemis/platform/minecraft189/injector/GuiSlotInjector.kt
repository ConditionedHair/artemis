package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiSlot")
internal object GuiSlotInjector : Injector() {
	private const val GUI_SLOT = "net/minecraft/client/gui/GuiSlot"
	private const val MOUSE_X = 3
	private const val MOUSE_Y = 4
	private const val SLOT = 8
	private const val SLOT_Y = 9

	@Modify("drawScreen", "(IIF)V")
	fun patchDrawScreen(method: MethodNode) {
		if (hasCallback(method, "drawScrollbar")) return
		val range = method.callsTo(hookSymbols, GUI_SLOT, "func_148135_f", "()I", expected = 1).single()
		method.instructions.insert(
			range,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("drawScrollbar", "(ILjava/lang/Object;)I"))
			},
		)
	}

	@Modify("drawSelectionBox", "(IIII)V")
	fun patchDrawSelectionBox(method: MethodNode) {
		if (hasCallback(method, "drawSelection")) return
		val selected = method.callsTo(hookSymbols, GUI_SLOT, "isSelected", "(I)Z", expected = 1).single()
		val index = selected.previous as? VarInsnNode
		require(index?.opcode == ILOAD && index.`var` == SLOT && (selected.next as? JumpInsnNode)?.opcode == IFEQ) {
			"GuiSlot.drawSelectionBox no longer checks isSelected with its slot"
		}
		val draw = method.callsTo(hookSymbols, GUI_SLOT, "drawSlot", "(IIIIII)V", expected = 1).single()
		val arguments = generateSequence(draw.previous) { it.previous }.filterIsInstance<VarInsnNode>().take(6).toList()
		require(arguments.map { it.`var` } == listOf(MOUSE_Y, MOUSE_X, SLOT_Y + 1, SLOT_Y, 1, SLOT)) {
			"GuiSlot.drawSelectionBox passes different variables to drawSlot"
		}
		method.instructions.insert(
			selected,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ILOAD, SLOT_Y))
				add(callback("drawSelection", "(ZLjava/lang/Object;I)Z"))
			},
		)
		method.instructions.insert(
			draw,
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				listOf(SLOT, SLOT_Y, MOUSE_X, MOUSE_Y).forEach { add(VarInsnNode(ILOAD, it)) }
				add(callback("drawPlay", "(Ljava/lang/Object;IIII)V"))
			},
		)
	}

	@JvmStatic
	fun drawScrollbar(range: Int, list: Any): Int = Minecraft189Lists.drawScrollbar(range, list)

	@JvmStatic
	fun drawSelection(selected: Boolean, list: Any, slotY: Int): Boolean =
		selected && !Minecraft189Lists.drawSelection(list, slotY)

	@JvmStatic
	fun drawPlay(list: Any, slot: Int, slotY: Int, mouseX: Int, mouseY: Int) =
		Minecraft189Lists.drawPlay(list, slot, slotY, mouseX, mouseY)
}
