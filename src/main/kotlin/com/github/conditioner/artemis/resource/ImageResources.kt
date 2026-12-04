package com.github.conditioner.artemis.resource

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
import java.awt.image.BufferedImage
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.function.BiFunction
import javax.imageio.ImageIO

/** Decodes resources at registration; uploads textures only on the game thread. */
object ImageResources {
    private val IMAGES = ConcurrentHashMap<String, BufferedImage>()
    private val TEXTURES = ConcurrentHashMap<String, Any?>()
    // This monitor guards pending uploads and image replacement ordering.
    private val PENDING_UPLOADS = linkedMapOf<String, BufferedImage>()

    fun registerEvents() {
        EventManager.register(this, this::createResources)
    }

    /** Takes stream ownership on every exit, including when the URL is invalid. */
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

    /** Uploaded texture, or a game resource location until the upload is complete. */
    @JvmStatic
    fun getResource(name: String): Any =
        TEXTURES[name] ?: ArtemisClient.platform.resourceLocation(name)

    /** Returns the shared decoded image, or null if it is not registered. */
    @JvmStatic fun getBufferedImage(name: String): BufferedImage? = IMAGES[name]

    /** Failed uploads are retried without blocking other images. */
    @JvmStatic
    fun createResources(event: TickEvent) {
        uploadPending { name, image -> ArtemisClient.platform.loadTexture(name, image) }
    }

    /** Internal upload seam, retaining the unmangled JVM name for existing callers. */
    @JvmStatic
    fun uploadPending(upload: BiFunction<String, BufferedImage, Any?>) {
        synchronized(PENDING_UPLOADS) {
            val iterator = PENDING_UPLOADS.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                try {
                    TEXTURES[entry.key] = upload.apply(entry.key, entry.value)
                    iterator.remove()
                } catch (failure: RuntimeException) {
                    System.err.println("[Artemis] Cannot upload resource ${entry.key}: $failure")
                }
            }
        }
    }
}
