package com.github.conditioner.artemis.platform.minecraft189

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Minecraft189ResourcePacksTest {
	@get:Rule val temporary = TemporaryFolder()

	@Test
	fun `zip textures need no directory records and support custom namespaces`() {
		val file = zip("assets/custom/textures/gui/icon.png")
		assertTrue(resourcePackContainsTextures(file))
		assertTrue(file.delete()) // The inspection must release its own ZIP handle.
	}

	@Test
	fun `non texture overlays and empty texture directories are ignored`() {
		assertFalse(resourcePackContainsTextures(zip("assets/minecraft/sounds/test.ogg")))
		assertFalse(resourcePackContainsTextures(zip("assets/minecraft/textures/")))
		assertFalse(resourcePackContainsTextures(zip("assets/minecraft/nottextures/icon.png")))
	}

	@Test
	fun `directory inspection observes nested edits`() {
		val root = temporary.newFolder()
		val texture = File(root, "assets/custom/textures/deep/icon.png")
		texture.parentFile.mkdirs()
		assertFalse(resourcePackContainsTextures(root))
		texture.writeText("texture")
		assertTrue(resourcePackContainsTextures(root))
		texture.delete()
		assertFalse(resourcePackContainsTextures(root))
	}

	@Test
	fun `missing and corrupt packs safely fail inspection`() {
		assertFalse(resourcePackContainsTextures(File(temporary.root, "missing.zip")))
		val corrupt = temporary.newFile()
		corrupt.writeText("not a ZIP")
		assertFalse(resourcePackContainsTextures(corrupt))
	}

	@Test
	fun `default pack asset contains colour rather than the greyscale unknown icon`() {
		ZipFile(File(".cache/minecraft/client-1.8.9.jar")).use { zip ->
			val image = zip.getInputStream(zip.getEntry(DEFAULT_PACK_ICON_RESOURCE.removePrefix("/")))
				.use { ImageIO.read(it) }
			val colored = (0 until image.height).sumOf { y ->
				(0 until image.width).count { x ->
					val pixel = image.getRGB(x, y)
					val r = pixel shr 16 and 255
					val g = pixel shr 8 and 255
					val b = pixel and 255
					maxOf(r, g, b) - minOf(r, g, b) > 20
				}
			}
			assertTrue("Default icon must retain the vanilla landscape's colour", colored > image.width * image.height / 4)
		}
	}

	private fun zip(name: String): File =
		temporary.newFile().apply {
			ZipOutputStream(outputStream()).use { zip ->
				zip.putNextEntry(ZipEntry(name))
				zip.closeEntry()
			}
		}
}
