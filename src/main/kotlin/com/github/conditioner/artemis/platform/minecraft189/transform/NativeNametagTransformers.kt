package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

private const val nametagHooks = "com/github/conditioner/artemis/platform/minecraft189/nametag/NativeNametagHooks"

private fun MethodNode.hasNametagHook(name: String) = instructions.toArray().filterIsInstance<MethodInsnNode>().any { it.owner == nametagHooks && it.name == name }

@Hook("net/minecraft/client/renderer/entity/Render")
class NametagRenderTransformer : ClassTransformer() {
	@Patch(name = "renderLivingLabel", desc = "(Lnet/minecraft/entity/Entity;Ljava/lang/String;DDDI)V")
	fun renderLivingLabel(method: MethodNode) {
		if (method.hasNametagHook("renderLabel")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc)[0].internalName)
		val range = method.instructions.toArray().filterIsInstance<JumpInsnNode>().first()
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
			var start: AbstractInsnNode = range.label.next
			while (start.opcode < 0) start = start.next
			method.instructions.insertBefore(start, paint)
		}
	}
}

@Hook("net/minecraft/client/renderer/entity/RendererLivingEntity")
class NametagLivingTransformer : ClassTransformer() {
	@Patch(name = "canRenderName", desc = "(Lnet/minecraft/entity/EntityLivingBase;)Z")
	fun canRenderName(method: MethodNode) {
		if (method.hasNametagHook("guiEnabled")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc)[0].internalName)
		val gui = method.instructions.toArray().filterIsInstance<MethodInsnNode>().single {
			it.owner == mappings["net/minecraft/client/Minecraft"] && RuntimeMappings.matchesMethod("net/minecraft/client/Minecraft", "isGuiEnabled", "()Z", it.name)
		}
		val camera = method.instructions.toArray().filterIsInstance<FieldInsnNode>().single {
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
		val sneak = method.instructions.toArray().filterIsInstance<MethodInsnNode>().last {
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

@Hook("net/minecraft/client/gui/inventory/GuiInventory")
class NametagInventoryTransformer : ClassTransformer() {
	@Patch(name = "drawEntityOnScreen", desc = "(IIIFFLnet/minecraft/entity/EntityLivingBase;)V")
	fun drawEntityOnScreen(method: MethodNode) {
		if (method.hasNametagHook("renderInventoryEntity")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc).last().internalName)
		val call = method.instructions.toArray().filterIsInstance<MethodInsnNode>().single {
			it.owner == mappings["net/minecraft/client/renderer/entity/RenderManager"] && it.desc == mappings.descriptor("(Lnet/minecraft/entity/Entity;DDDFF)Z") && RuntimeMappings.matchesMethod("net/minecraft/client/renderer/entity/RenderManager", "renderEntityWithPosYaw", "(Lnet/minecraft/entity/Entity;DDDFF)Z", it.name)
		}
		method.instructions.set(call, MethodInsnNode(INVOKESTATIC, nametagHooks, "renderInventoryEntity", mappings.descriptor("(Lnet/minecraft/client/renderer/entity/RenderManager;Lnet/minecraft/entity/Entity;DDDFF)Z"), false))
	}
}
