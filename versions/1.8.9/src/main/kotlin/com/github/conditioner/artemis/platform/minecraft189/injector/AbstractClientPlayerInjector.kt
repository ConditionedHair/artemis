package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mod.impl.capes.CapesMod
import net.minecraft.client.entity.AbstractClientPlayer

@Hook("net/minecraft/client/entity/AbstractClientPlayer")
internal object AbstractClientPlayerInjector : Injector() {
	@JvmStatic
	@Inject("getLocationCape", "()Lnet/minecraft/util/ResourceLocation;", At("RETURN"), Effect.REPLACE_RESULT)
	fun capeTexture(vanilla: Any?, player: Any): Any? =
		CapesMod.cape((player as AbstractClientPlayer).gameProfile.name)?.texture ?: vanilla
}
