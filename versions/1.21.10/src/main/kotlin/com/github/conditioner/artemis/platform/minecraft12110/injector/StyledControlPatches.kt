package com.github.conditioner.artemis.platform.minecraft12110.injector

import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

internal const val RENDER_WIDGET_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
internal const val RENDER_CONTENT_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V"
internal const val MOUSE_CLICKED_DESC = "(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
internal const val GUI_GRAPHICS = "net/minecraft/client/gui/GuiGraphics"
internal const val SPRITE_DESC =
	"(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIII)V"
internal const val SELECTION_ENTRY = "net/minecraft/client/gui/components/AbstractSelectionList\$Entry"
internal const val ANY = "Ljava/lang/Object;"
internal const val SPRITE_CALLBACK_DESC = "($ANY$ANY${ANY}IIII)V"

internal fun returnIf(condition: InsnList.() -> Unit): InsnList =
	InsnList().apply {
		val vanilla = LabelNode()
		condition()
		add(JumpInsnNode(IFEQ, vanilla))
		add(InsnNode(RETURN))
		add(vanilla)
		add(FrameNode(F_SAME, 0, null, 0, null))
	}

internal fun MethodNode.requireInstructionFirst() {
	val head = instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
	require(head != null && head !is FrameNode) { "$name of a styled control now starts with a frame or no code" }
}

internal fun MethodNode.drawFirst(draw: MethodInsnNode) {
	requireInstructionFirst()
	instructions.insert(
		returnIf {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(draw)
		},
	)
}

internal fun MethodNode.callsTo(owner: String, name: String, desc: String): List<MethodInsnNode> {
	val mappedName = hookSymbols.method(owner, name, desc)
	val mappedDesc = hookSymbols.descriptor(desc)
	return instructions.toArray().filterIsInstance<MethodInsnNode>().filter { it.name == mappedName && it.desc == mappedDesc }
}

internal fun MethodNode.callsTo(owner: String, name: String, desc: String, expected: Int): List<MethodInsnNode> =
	callsTo(owner, name, desc).also {
		require(it.size == expected) { "${this.name} calls $owner.$name ${it.size} times, expected $expected" }
	}

internal fun MethodNode.redirect(calls: List<MethodInsnNode>, replacement: MethodInsnNode) =
	calls.forEach { instructions.set(it, replacement.clone(emptyMap())) }

internal fun MethodNode.redirectSprites(expected: Int, replacement: MethodInsnNode) =
	redirect(callsTo(GUI_GRAPHICS, "blitSprite", SPRITE_DESC, expected), replacement)

internal fun MethodNode.playOnClick(playClicked: MethodInsnNode) {
	requireInstructionFirst()
	instructions.insert(
		InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ILOAD, 2))
			add(playClicked)
			add(VarInsnNode(ISTORE, 2))
		},
	)
}
