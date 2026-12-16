package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags
import net.minecraft.client.renderer.entity.Render
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/RendererLivingEntity")
internal object RendererLivingEntityInjector : Injector() {
	@Modify(name = "canRenderName", desc = "(Lnet/minecraft/entity/EntityLivingBase;)Z")
	fun canRenderName(method: MethodNode) {
		if (hasCallback(method, "nametagGuiEnabled")) return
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
			add(callback("nametagGuiEnabled", "(ZLjava/lang/Object;)Z"))
		})
		method.instructions.insert(camera, callback("nametagIsCamera", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
		comparison.opcode = if (comparison.opcode == IF_ACMPEQ) IFNE else IFEQ
	}

	@Modify(name = "renderName", desc = "(Lnet/minecraft/entity/EntityLivingBase;DDD)V")
	fun renderName(method: MethodNode) {
		if (hasCallback(method, "nametagSneaking")) return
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
			add(callback("nametagSneaking", "(Ljava/lang/Object;Ljava/lang/Object;DDD)Z"))
			add(JumpInsnNode(IFNE, skip.label))
		})
	}

	/** canRenderName, after Minecraft.isGuiEnabled(). */
	@JvmStatic
	fun nametagGuiEnabled(vanilla: Boolean, entity: Any): Boolean = Minecraft189Nametags.guiEnabled(vanilla, entity as Entity)

	/** canRenderName, in place of `entity == renderManager.livingPlayer`. */
	@JvmStatic
	fun nametagIsCamera(entity: Any, camera: Any?): Boolean = Minecraft189Nametags.isCameraEntity(entity as Entity, camera as Entity?)

	/** renderName's sneaking branch; true takes vanilla's exit. */
	@JvmStatic
	fun nametagSneaking(renderer: Any, entity: Any, x: Double, y: Double, z: Double): Boolean =
		Minecraft189Nametags.renderSneaking(renderer as Render<*>, entity as EntityLivingBase, x, y, z)
}
