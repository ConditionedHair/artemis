package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers
import net.minecraft.client.renderer.RenderType
import net.minecraft.world.entity.player.PlayerSkin

@Hook("net/minecraft/client/renderer/PlayerSkinRenderCache")
internal object PlayerSkinRenderCacheInjector : Injector() {
	@JvmStatic
	@Inject(
		"playerSkinRenderType",
		"(Lnet/minecraft/world/entity/player/PlayerSkin;)Lnet/minecraft/client/renderer/RenderType;",
		At("RETURN"),
		Effect.REPLACE_RESULT,
	)
	fun headRenderType(vanilla: Any, skin: Any): Any =
		vanilla.also { Minecraft12110SkinLayers.headSkin(it as RenderType, skin as PlayerSkin) }
}
