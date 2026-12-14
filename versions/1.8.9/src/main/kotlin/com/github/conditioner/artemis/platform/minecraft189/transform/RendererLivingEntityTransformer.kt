package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/RendererLivingEntity")
class RendererLivingEntityTransformer : ClassTransformer() {
	@Patch(name = "canRenderName", desc = "(Lnet/minecraft/entity/EntityLivingBase;)Z")
	fun canRenderName(method: MethodNode) {
		if (method.hasNametagHook("guiEnabled")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc)[0].internalName)
		val gui = method.instructions.filterIsInstance<MethodInsnNode>().single {
			it.owner == mappings["net/minecraft/client/Minecraft"] && RuntimeMappings.matchesMethod("net/minecraft/client/Minecraft", "isGuiEnabled", "()Z", it.name)
		}
		val camera = method.instructions.filterIsInstance<FieldInsnNode>().single {
			it.owner == mappings["net/minecraft/client/renderer/entity/RenderManager"] && RuntimeMappings.matchesField("net/minecraft/client/renderer/entity/RenderManager", "livingPlayer", it.name)
		}
		val comparison = camera.next as JumpInsnNode
		require(comparison.opcode == IF_ACMPEQ || comparison.opcode == IF_ACMPNE)
		method.instructions.insert(gui, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(MethodInsnNode(INVOKESTATIC, nametagHooks, "guiEnabled", mappings.descriptor("(ZLnet/minecraft/entity/Entity;)Z"), false))
		})
		method.instructions.insert(camera, MethodInsnNode(INVOKESTATIC, nametagHooks, "isCameraEntity", mappings.descriptor("(Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;)Z"), false))
		comparison.opcode = if (comparison.opcode == IF_ACMPEQ) IFNE else IFEQ
	}

	@Patch(name = "renderName", desc = "(Lnet/minecraft/entity/EntityLivingBase;DDD)V")
	fun renderName(method: MethodNode) {
		if (method.hasNametagHook("renderSneaking")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc)[0].internalName)
		val sneak = method.instructions.filterIsInstance<MethodInsnNode>().last {
			RuntimeMappings.matchesMethod("net/minecraft/entity/Entity", "isSneaking", "()Z", it.name) && it.desc == "()Z"
		}
		val branch = sneak.next as JumpInsnNode
		require(branch.opcode == IFEQ)
		val skip = generateSequence(branch.next) { it.next }.takeWhile { it !== branch.label }.filterIsInstance<JumpInsnNode>().last { it.opcode == GOTO }
		// Paint only after vanilla eligibility AND strict range gates. Reuse the native
		// sneak-branch exit, retaining OptiFine's configurable ranges and Forge post event.
		method.instructions.insert(branch, InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(DLOAD, 2))
			add(VarInsnNode(DLOAD, 4))
			add(VarInsnNode(DLOAD, 6))
			add(MethodInsnNode(INVOKESTATIC, nametagHooks, "renderSneaking", mappings.descriptor("(Lnet/minecraft/client/renderer/entity/Render;Lnet/minecraft/entity/EntityLivingBase;DDD)Z"), false))
			add(JumpInsnNode(IFNE, skip.label))
		})
	}
}
