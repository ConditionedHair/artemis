package com.github.conditioner.artemis.cape

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.IOException
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream

internal class CapeImage private constructor(val image: BufferedImage, val hasElytra: Boolean) {
	companion object {
		const val MAX_WIDTH = 2048
		const val MAX_HEIGHT = 1024
		private const val VANILLA_WIDTH = 64
		private const val VANILLA_HEIGHT = 32

		fun decode(png: ByteArray): CapeImage? =
			try {
				readPng(png)?.let(::pad)
			} catch (_: IOException) {
				null
			} catch (_: RuntimeException) {
				null
			}

		private fun readPng(png: ByteArray): BufferedImage? {
			val reader = ImageIO.getImageReadersByFormatName("png").next()
			return try {
				MemoryCacheImageInputStream(ByteArrayInputStream(png)).use { input ->
					reader.input = input
					val fits = reader.getWidth(0) <= MAX_WIDTH && reader.getHeight(0) <= MAX_HEIGHT
					if (fits) reader.read(0) else null
				}
			} finally {
				reader.dispose()
			}
		}

		private fun pad(source: BufferedImage): CapeImage {
			val scale = generateSequence(1) { it * 2 }
				.first { VANILLA_WIDTH * it >= source.width && VANILLA_HEIGHT * it >= source.height }
			val padded = BufferedImage(VANILLA_WIDTH * scale, VANILLA_HEIGHT * scale, BufferedImage.TYPE_INT_ARGB)
			val pixels = source.getRGB(0, 0, source.width, source.height, null, 0, source.width)
			padded.setRGB(0, 0, source.width, source.height, pixels, 0, source.width)
			return CapeImage(padded, hasElytra = source.width > padded.height)
		}
	}
}
