package com.github.conditioner.artemis.util

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import java.awt.image.BufferedImage
import java.io.IOException
import javax.imageio.ImageIO
import kotlin.math.log2

object ImageResources {
	private const val MOST_LEVELS = 4

	private val textures = mutableMapOf<String, List<Any>>()
	private val pendingUploads = linkedMapOf<String, List<BufferedImage>>()

	fun registerEvents() {
		EventManager.register<TickEvent> { uploadPending() }
	}

	fun load(name: String) {
		val resource = requireNotNull(javaClass.getResource("/$name")) { "Missing packaged resource: $name" }
		pendingUploads[name] =
			try {
				levels(ImageIO.read(resource) ?: throw IOException("Unsupported image format"))
			} catch (failure: IOException) {
				throw IllegalStateException("Cannot read packaged resource: $name", failure)
			}
	}

	fun texture(name: String, texelsPerUnit: Double): Any {
		val levels = textures[name] ?: return ArtemisClient.platform.resourceLocation(name)
		val texelsPerPixel = texelsPerUnit / ArtemisClient.platform.pixelsPerUnit
		return levels[log2(texelsPerPixel.coerceAtLeast(1.0)).toInt().coerceAtMost(levels.lastIndex)]
	}

	fun uploadPending() {
		for ((name, images) in pendingUploads.toList()) {
			try {
				textures[name] =
					images.mapIndexed { level, image -> ArtemisClient.platform.loadTexture("$level-$name", image, smooth = true) }
				pendingUploads.remove(name)
			} catch (failure: RuntimeException) {
				System.err.println("[Artemis] Cannot upload resource $name: $failure")
			}
		}
	}

	private fun levels(image: BufferedImage): List<BufferedImage> =
		generateSequence(image) { if (it.width % 2 == 0 && it.height % 2 == 0) halved(it) else null }
			.take(MOST_LEVELS)
			.toList()

	private fun halved(image: BufferedImage): BufferedImage {
		val half = BufferedImage(image.width / 2, image.height / 2, BufferedImage.TYPE_INT_ARGB)
		for (y in 0 until half.height) {
			for (x in 0 until half.width) {
				half.setRGB(x, y, average(image.getRGB(x * 2, y * 2, 2, 2, null, 0, 2)))
			}
		}
		return half
	}

	private fun average(pixels: IntArray): Int {
		val alpha = pixels.sumOf { it ushr 24 }
		if (alpha == 0) return 0
		fun channel(shift: Int) = (pixels.sumOf { (it ushr 24) * (it ushr shift and 0xff) } + alpha / 2) / alpha
		val opacity = (alpha + pixels.size / 2) / pixels.size
		return (opacity shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
	}
}
