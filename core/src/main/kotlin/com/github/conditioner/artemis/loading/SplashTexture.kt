package com.github.conditioner.artemis.loading

import java.nio.ByteBuffer
import javax.imageio.ImageIO

/** Bundled splash artwork, decoded without a game resource manager or graphics context. */
enum class SplashTexture(private val resource: String) {
	FONT("/startup-font.png"),
	MARK("/artemis-mark.png"),
	LIGHT_MARK("/artemis-mark-light.png");

	/** Top-to-bottom RGBA8 pixels in a direct buffer ready for upload. */
	fun decode(): Pixels {
		val image = checkNotNull(javaClass.getResourceAsStream(resource)).use { checkNotNull(ImageIO.read(it)) }
		if (this == FONT) check(image.width == FONT_WIDTH && image.height == FONT_HEIGHT)
		val rgba = ByteBuffer.allocateDirect(image.width * image.height * 4)
		for (y in 0 until image.height) {
			for (x in 0 until image.width) {
				val pixel = image.getRGB(x, y)
				if (this == FONT) {
					repeat(3) { rgba.put(255.toByte()) }
				} else {
					rgba.put((pixel ushr 16).toByte()).put((pixel ushr 8).toByte()).put(pixel.toByte())
				}
				rgba.put((pixel ushr 24).toByte())
			}
		}
		rgba.flip()
		return Pixels(image.width, image.height, rgba)
	}

	class Pixels(val width: Int, val height: Int, val rgba: ByteBuffer)

	internal companion object {
		const val FONT_WIDTH = 1024
		const val FONT_HEIGHT = 512
	}
}
