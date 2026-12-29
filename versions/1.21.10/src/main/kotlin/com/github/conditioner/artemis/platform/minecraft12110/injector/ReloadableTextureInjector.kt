package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers
import net.minecraft.client.renderer.texture.ReloadableTexture
import net.minecraft.client.renderer.texture.TextureContents

@Hook("net/minecraft/client/renderer/texture/ReloadableTexture")
internal object ReloadableTextureInjector : Injector() {
	@JvmStatic
	@Inject("apply", "(Lnet/minecraft/client/renderer/texture/TextureContents;)V", At("HEAD"))
	fun textureLoaded(texture: Any, contents: Any) =
		Minecraft12110SkinLayers.textureLoaded((texture as ReloadableTexture).resourceId(), (contents as TextureContents).image())
}
