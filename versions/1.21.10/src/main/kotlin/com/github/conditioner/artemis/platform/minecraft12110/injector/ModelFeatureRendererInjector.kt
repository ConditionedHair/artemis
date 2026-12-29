package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.SubmitNodeStorage

@Hook("net/minecraft/client/renderer/feature/ModelFeatureRenderer")
internal object ModelFeatureRendererInjector : Injector() {
	private const val RENDER_MODEL =
		"(Lnet/minecraft/client/renderer/SubmitNodeStorage\$ModelSubmit;Lnet/minecraft/client/renderer/RenderType;" +
			"Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/renderer/OutlineBufferSource;" +
			"Lnet/minecraft/client/renderer/MultiBufferSource\$BufferSource;)V"

	@JvmStatic
	@Inject("renderModel", RENDER_MODEL, At("HEAD"))
	fun beginSkinLayers(renderer: Any, submit: Any, renderType: Any) =
		Minecraft12110SkinLayers.begin(submit as SubmitNodeStorage.ModelSubmit<*>, renderType as RenderType)

	@JvmStatic
	@Inject("renderModel", RENDER_MODEL, At("RETURN"))
	fun endSkinLayers() = Minecraft12110SkinLayers.end()
}
