package com.github.conditioner.artemis.resource

import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test

class ImageResourcesTest {
    @Test
    fun registrationDecodesJarEntryPathsAndClosesTheStream() {
        val stream = imageStream(0xff123456.toInt())
        ImageResources.addResourceToLoad(URL("jar:file:/unused.jar!/tests/image.png"), stream)
        assertTrue(stream.closed)
        assertEquals(
            0xff123456.toInt(),
            ImageResources.getBufferedImage("tests/image.png")!!.getRGB(0, 0),
        )
    }

    @Test
    fun registrationReplacesImagesAndUsesTheFileNameForNonJarUrls() {
        val url = URL("file:/unused/replacement.png")
        ImageResources.addResourceToLoad(url, imageStream(0xff112233.toInt()))
        ImageResources.addResourceToLoad(url, imageStream(0xff445566.toInt()))
        assertEquals(
            0xff445566.toInt(),
            ImageResources.getBufferedImage("replacement.png")!!.getRGB(0, 0),
        )
        assertNull(ImageResources.getBufferedImage("unregistered-image.png"))
    }

    @Test
    fun failedDecodeClosesStreamAndDoesNotPublishAnImage() {
        val stream = TrackingStream(byteArrayOf(1, 2, 3))
        try {
            ImageResources.addResourceToLoad(URL("file:/invalid-image.png"), stream)
            fail("Expected image decoding failure")
        } catch (failure: IllegalStateException) {
            assertTrue(failure.cause is IOException)
        }
        assertTrue(stream.closed)
        assertNull(ImageResources.getBufferedImage("invalid-image.png"))
    }

    @Test
    fun invalidUrlStillClosesOwnedStream() {
        val stream = imageStream(0xff000000.toInt())
        try {
            ImageResources.addResourceToLoad(null, stream)
            fail("Expected URL validation failure")
        } catch (expected: IllegalArgumentException) {
            assertTrue(stream.closed)
        }
    }

    @Test
    fun failedUploadsAreRetriedWithoutStarvingOtherResources() {
        // Drain registrations left by other tests without needing a game context.
        ImageResources.uploadPending { name, _ -> name }
        ImageResources.addResourceToLoad(
            URL("file:/retry-first.png"),
            imageStream(0xff000001.toInt()),
        )
        ImageResources.addResourceToLoad(
            URL("file:/retry-second.png"),
            imageStream(0xff000002.toInt()),
        )
        val attempts = ArrayList<String>()
        val texture = Any()
        ImageResources.uploadPending { name, _ ->
            attempts.add(name)
            if (name == "retry-first.png") throw IllegalStateException("simulated upload failure")
            texture
        }
        assertEquals(listOf("retry-first.png", "retry-second.png"), attempts)
        assertSame(texture, ImageResources.getResource("retry-second.png"))
        attempts.clear()
        ImageResources.uploadPending { name, _ ->
            attempts.add(name)
            texture
        }
        assertEquals(listOf("retry-first.png"), attempts)
        assertSame(texture, ImageResources.getResource("retry-first.png"))
        ImageResources.uploadPending { _, _ ->
            fail("Completed uploads must not run twice")
            null
        }
    }

    private fun imageStream(color: Int): TrackingStream {
        val image = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, color)
        val bytes = ByteArrayOutputStream()
        ImageIO.write(image, "png", bytes)
        return TrackingStream(bytes.toByteArray())
    }

    private class TrackingStream(bytes: ByteArray) : ByteArrayInputStream(bytes) {
        var closed = false

        override fun close() {
            closed = true
            super.close()
        }
    }
}
