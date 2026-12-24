package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.SubmitNodeCollection

@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer")
internal object NameTagFeatureRendererInjector : Injector() {
	@JvmStatic
	@Inject("render", "(Lnet/minecraft/client/renderer/SubmitNodeCollection;Lnet/minecraft/client/renderer/MultiBufferSource\$BufferSource;Lnet/minecraft/client/gui/Font;)V", At("HEAD"))
	fun nametagsRender(renderer: Any, collection: Any, buffers: Any, font: Any) =
		Minecraft12110Nametags.render((collection as SubmitNodeCollection).nameTagSubmits, buffers as MultiBufferSource, font as Font)
}
