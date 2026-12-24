package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import java.awt.RenderingHints
import java.awt.image.BufferedImage

@Hook("net/minecraft/client/resources/AbstractResourcePack")
internal object AbstractResourcePackInjector : Injector() {
	private const val ICON_SIZE = 64

	@JvmStatic
	@Inject("getPackImage", "()Ljava/awt/image/BufferedImage;", At("RETURN"), Effect.REPLACE_RESULT)
	fun scalePackImage(image: BufferedImage?): BufferedImage? {
		if (image == null || (image.width <= ICON_SIZE && image.height <= ICON_SIZE)) return image
		val scaled = BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB)
		val graphics = scaled.createGraphics()
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
			graphics.drawImage(image, 0, 0, ICON_SIZE, ICON_SIZE, null)
		} finally {
			graphics.dispose()
		}
		return scaled
	}
}
