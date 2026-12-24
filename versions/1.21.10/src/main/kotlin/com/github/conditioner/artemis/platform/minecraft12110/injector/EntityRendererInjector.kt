package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/EntityRenderer")
internal object EntityRendererInjector : Injector() {
	private const val ENTITY_RENDERER = "net/minecraft/client/renderer/entity/EntityRenderer"

	@Modify("extractRenderState", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V")
	fun patchExtractRenderState(method: MethodNode) {
		val show = method.callsTo(hookSymbols, ENTITY_RENDERER, "shouldShowName", "(Lnet/minecraft/world/entity/Entity;D)Z", expected = 1).single()
		method.instructions.insert(show, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagVisible", "(ZLjava/lang/Object;)Z"))
		})
	}

	@Modify("shouldRender", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z")
	fun patchShouldRender(method: MethodNode) {
		if (hasCallback(method, "cullingCandidate")) return
		val boxDesc = "(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/AABB;"
		val owner = hookSymbols[ENTITY_RENDERER]
		val name = hookSymbols.method(ENTITY_RENDERER, "getBoundingBoxForCulling", boxDesc)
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

	@JvmStatic
	fun cullingCandidate(entity: Any, box: Any) = Minecraft12110EntityCulling.entityCandidate(entity as Entity, box as AABB)

	@JvmStatic
	fun nametagVisible(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.nameVisible(vanilla, entity as Entity)
}
