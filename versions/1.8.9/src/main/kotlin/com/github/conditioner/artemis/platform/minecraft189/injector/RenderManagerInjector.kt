package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.entity.Entity

@Hook("net/minecraft/client/renderer/entity/RenderManager")
internal object RenderManagerInjector : Injector() {
	@JvmStatic
	@Inject("shouldRender", "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDD)Z", At("RETURN"), Effect.REPLACE_RESULT)
	fun cullingEntityVisible(vanilla: Boolean, manager: Any, entity: Any): Boolean =
		Minecraft189EntityCulling.entityVisible(vanilla, entity as Entity)
}
