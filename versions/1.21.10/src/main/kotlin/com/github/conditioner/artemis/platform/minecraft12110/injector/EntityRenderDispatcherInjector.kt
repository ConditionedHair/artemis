package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import net.minecraft.world.entity.Entity

@Hook("net/minecraft/client/renderer/entity/EntityRenderDispatcher")
internal object EntityRenderDispatcherInjector : Injector() {
	@JvmStatic
	@Inject("shouldRender", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z", At("RETURN"), Effect.REPLACE_RESULT)
	fun cullingEntityVisible(vanilla: Boolean, dispatcher: Any, entity: Any): Boolean =
		Minecraft12110EntityCulling.entityVisible(vanilla, entity as Entity)
}
