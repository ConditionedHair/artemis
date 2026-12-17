package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import org.objectweb.asm.Opcodes.ARETURN
import org.objectweb.asm.tree.MethodNode

/**
 * Permanent MemoryFix port: resource pack icons larger than [ICON_SIZE] are scaled down as they
 * are read, so the pack screen does not keep full-size textures for every listed pack.
 */
@Hook("net/minecraft/client/resources/AbstractResourcePack")
internal object AbstractResourcePackInjector : Injector() {
	private const val ICON_SIZE = 64
	private const val SCALE = "scalePackImage"

	@Modify(name = "getPackImage", desc = "()Ljava/awt/image/BufferedImage;")
	@JvmStatic
	fun patchGetPackImage(method: MethodNode) {
		if (hasCallback(method, SCALE)) return
		// Image in, image out: the stack and frames at each return are unchanged.
		method.instructions
			.filter { it.opcode == ARETURN }
			.forEach {
				method.instructions.insertBefore(
					it,
					callback(SCALE, "(Ljava/awt/image/BufferedImage;)Ljava/awt/image/BufferedImage;"),
				)
			}
	}

	@JvmStatic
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
