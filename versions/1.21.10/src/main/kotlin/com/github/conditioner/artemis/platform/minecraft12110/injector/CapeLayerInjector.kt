package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Capes
import net.minecraft.resources.ResourceLocation
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/layers/CapeLayer")
internal object CapeLayerInjector : Injector() {
	private const val RENDER_TYPE = "net/minecraft/client/renderer/RenderType"
	private const val ENTITY_SOLID = "(Lnet/minecraft/resources/ResourceLocation;)L$RENDER_TYPE;"

	@Modify("submit", "(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/AvatarRenderState;FF)V")
	fun patchSubmit(method: MethodNode) {
		if (hasCallback(method, "capeRenderType")) return
		val owner = hookSymbols[RENDER_TYPE]
		val name = hookSymbols.method(RENDER_TYPE, "entitySolid", ENTITY_SOLID)
		val desc = hookSymbols.descriptor(ENTITY_SOLID)
		val solid = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.owner == owner && it.name == name && it.desc == desc }
		method.instructions.insert(solid, TypeInsnNode(CHECKCAST, owner))
		method.instructions.set(solid, callback("capeRenderType", "(Ljava/lang/Object;)Ljava/lang/Object;"))
	}

	@JvmStatic
	fun capeRenderType(texture: Any): Any = Minecraft12110Capes.renderType(texture as ResourceLocation)
}
