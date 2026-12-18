package com.github.conditioner.artemis.resource

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import java.awt.image.BufferedImage
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.function.BiFunction
import javax.imageio.ImageIO

object ImageResources {
	private val IMAGES = ConcurrentHashMap<String, BufferedImage>()
	private val TEXTURES = ConcurrentHashMap<String, Any>()
	private val PENDING_UPLOADS = linkedMapOf<String, BufferedImage>()

	fun registerEvents() {
		EventManager.register(this, this::createResources)
	}

	@JvmStatic
	fun addResourceToLoad(url: URL?, stream: InputStream?) {
		requireNotNull(stream) { "Resource URL and stream are required" }
		try {
			stream.use { input ->
				requireNotNull(url) { "Resource URL and stream are required" }
				val image =
					ImageIO.read(input) ?: throw IOException("Unsupported image format: $url")
				val name = resourceName(url)
				synchronized(PENDING_UPLOADS) {
					IMAGES[name] = image
					PENDING_UPLOADS[name] = image
				}
			}
		} catch (failure: IOException) {
			throw IllegalStateException("Cannot read Artemis resource $url", failure)
		}
	}

	private fun resourceName(url: URL): String {
		val path = url.path
		val entrySeparator = path.lastIndexOf("!/")
		return if (entrySeparator >= 0) path.substring(entrySeparator + 2)
		else path.substring(path.lastIndexOf('/') + 1)
	}

	@JvmStatic
	fun getResource(name: String): Any =
		TEXTURES[name] ?: ArtemisClient.platform.resourceLocation(name)

	@JvmStatic fun getBufferedImage(name: String): BufferedImage? = IMAGES[name]

	@JvmStatic
	fun createResources(event: TickEvent) {
		uploadPending { name, image -> ArtemisClient.platform.loadTexture(name, image) }
	}

	@JvmStatic
	fun uploadPending(upload: BiFunction<String, BufferedImage, Any?>) {
		synchronized(PENDING_UPLOADS) {
			PENDING_UPLOADS.entries.toList().forEach { (name, image) ->
				try {
					TEXTURES[name] = requireNotNull(upload.apply(name, image)) { name }
					PENDING_UPLOADS.remove(name)
				} catch (failure: RuntimeException) {
					System.err.println("[Artemis] Cannot upload resource $name: $failure")
				}
			}
		}
	}
}
