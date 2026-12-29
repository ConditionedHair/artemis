package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers
import java.awt.image.BufferedImage
import net.minecraft.client.renderer.ThreadDownloadImageData

@Hook("net/minecraft/client/renderer/ThreadDownloadImageData")
internal object ThreadDownloadImageDataInjector : Injector() {
	@JvmStatic
	@Inject("setBufferedImage", "(Ljava/awt/image/BufferedImage;)V", At("HEAD"))
	fun skinLoaded(texture: Any, image: Any?) =
		Minecraft189SkinLayers.skinLoaded(texture as ThreadDownloadImageData, image as BufferedImage?)
}
