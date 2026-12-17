package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Every renderer's name decision is stored here, including those that bypass LivingEntityRenderer.
 * Entity culling also records its candidates here, with each renderer's own culling box.
 */
@Hook("net/minecraft/client/renderer/entity/EntityRenderer")
internal object EntityRendererInjector : Injector() {
	@Modify("extractRenderState", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V")
	fun patchExtractRenderState(method: MethodNode) {
		val show = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.owner == "hnx" && it.name == "a" && it.desc == "(Lcdv;D)Z" }
		method.instructions.insert(show, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagVisible", "(ZLjava/lang/Object;)Z"))
		})
	}

	/**
	 * After the entity's own getBoundingBoxForCulling and before vanilla inflates it for the frustum.
	 * The leash holder's box, read later in the method, is left alone. Entities that return earlier
	 * (out of range, or not affected by culling) are never candidates.
	 */
	@Modify("shouldRender", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z")
	fun patchShouldRender(method: MethodNode) {
		if (hasCallback(method, "cullingCandidate")) return
		val renderer = "net/minecraft/client/renderer/entity/EntityRenderer"
		val boxDesc = "(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/AABB;"
		val owner = hookSymbols[renderer]
		val name = hookSymbols.method(renderer, "getBoundingBoxForCulling", boxDesc)
		val desc = hookSymbols.descriptor(boxDesc)
		val box = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.first { it.owner == owner && it.name == name && it.desc == desc }
		val operands = generateSequence(box.previous) { it.previous }.filter { it.opcode >= 0 }.take(2).toList()
		check(operands.map { (it as? VarInsnNode)?.`var` } == listOf(1, 0)) {
			"Expected shouldRender's first getBoundingBoxForCulling call to read this entity"
		}
		method.instructions.insert(box, InsnList().apply {
			add(InsnNode(DUP))
			add(VarInsnNode(ALOAD, 1))
			add(InsnNode(SWAP))
			add(callback("cullingCandidate", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}

	/** shouldRender, with the entity's culling box. */
	@JvmStatic
	fun cullingCandidate(entity: Any, box: Any) = Minecraft12110EntityCulling.entityCandidate(entity as Entity, box as AABB)

	/** After shouldShowName. */
	@JvmStatic
	fun nametagVisible(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.nameVisible(vanilla, entity as Entity)
}
