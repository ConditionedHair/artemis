package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.renderer.entity.RenderPlayer

@Hook("net/minecraft/client/renderer/entity/RenderPlayer")
internal object RenderPlayerInjector : Injector() {
	@JvmStatic
	@Inject("<init>", "(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V", At("RETURN"))
	fun installSkinLayers(renderer: Any) = Minecraft189SkinLayers.install(renderer as RenderPlayer)

	@JvmStatic
	@Inject("setModelVisibilities", "(Lnet/minecraft/client/entity/AbstractClientPlayer;)V", At("HEAD"))
	fun bindSkinLayers(renderer: Any, player: Any) =
		Minecraft189SkinLayers.bindPlayer(renderer as RenderPlayer, player as AbstractClientPlayer)
}
