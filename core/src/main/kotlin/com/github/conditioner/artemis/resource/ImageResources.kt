package com.github.conditioner.artemis.resource

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import java.awt.image.BufferedImage
import java.io.IOException
import javax.imageio.ImageIO

object ImageResources {
	private val textures = mutableMapOf<String, Any>()
	private val pendingUploads = linkedMapOf<String, BufferedImage>()

	fun registerEvents() {
		EventManager.register<TickEvent> { uploadPending() }
	}

	fun load(name: String) {
		val resource = requireNotNull(javaClass.getResource("/$name")) { "Missing packaged resource: $name" }
		pendingUploads[name] =
			try {
				ImageIO.read(resource) ?: throw IOException("Unsupported image format")
			} catch (failure: IOException) {
				throw IllegalStateException("Cannot read packaged resource: $name", failure)
			}
	}

	fun texture(name: String): Any = textures[name] ?: ArtemisClient.platform.resourceLocation(name)

	private fun uploadPending() {
		for ((name, image) in pendingUploads.toList()) {
			try {
				textures[name] = ArtemisClient.platform.loadTexture(name, image)
				pendingUploads.remove(name)
			} catch (failure: RuntimeException) {
				System.err.println("[Artemis] Cannot upload resource $name: $failure")
			}
		}
	}
}
