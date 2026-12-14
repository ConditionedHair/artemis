package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/Render")
class RenderTransformer : ClassTransformer() {
	@Patch(name = "renderLivingLabel", desc = "(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V")
	fun renderLivingLabel(method: MethodNode) {
		if (method.hasNametagHook("renderLabel")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc)[0].internalName)
		val range = method.instructions.filterIsInstance<JumpInsnNode>().first()
		require(range.opcode == IFGT || range.opcode == IFLE)
		// Retain the exact vanilla range comparison, including OptiFine's spelling.
		val paint = InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(DLOAD, 3))
			add(VarInsnNode(DLOAD, 5))
			add(VarInsnNode(DLOAD, 7))
			add(MethodInsnNode(INVOKESTATIC, nametagHooks, "renderLabel", mappings.descriptor("(Lnet/minecraft/client/renderer/entity/Render;Lnet/minecraft/entity/Entity;Ljava/lang/String;DDD)Z"), false))
		}
		if (range.opcode == IFGT) {
			paint.add(JumpInsnNode(IFNE, range.label))
			method.instructions.insert(range, paint)
		} else {
			val vanilla = LabelNode()
			paint.add(JumpInsnNode(IFEQ, vanilla))
			paint.add(InsnNode(RETURN))
			paint.add(vanilla)
			paint.add(FrameNode(F_SAME, 0, null, 0, null))
			val start = generateSequence(range.label.next) { it.next }.first { it.opcode >= 0 }
			method.instructions.insertBefore(start, paint)
		}
	}
}
