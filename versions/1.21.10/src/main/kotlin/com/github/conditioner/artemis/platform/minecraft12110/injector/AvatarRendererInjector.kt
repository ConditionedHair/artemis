package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.resources.ResourceLocation

@Hook("net/minecraft/client/renderer/entity/player/AvatarRenderer")
internal object AvatarRendererInjector : Injector() {
	@JvmStatic
	@Inject(
		"renderHand",
		"(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I" +
			"Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/model/geom/ModelPart;Z)V",
		At("HEAD"),
	)
	fun bindHandLayer(renderer: Any, pose: Any, collector: Any, light: Int, skin: Any, arm: Any) =
		Minecraft12110SkinLayers.bindHand(skin as ResourceLocation, arm as ModelPart)
}
