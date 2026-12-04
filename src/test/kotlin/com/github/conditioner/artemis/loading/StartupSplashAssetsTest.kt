package com.github.conditioner.artemis.loading

import java.io.File
import java.util.jar.JarFile
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode

class StartupSplashAssetsTest {
	@Test
	fun earlyFontIsPackagedWithValidGlyphMetricsAndTransparentPixels() {
		JarFile(File(System.getProperty("artemis.agentJar"))).use { jar ->
			val widths =
				jar.getInputStream(jar.getJarEntry("startup-font-widths.txt"))
					.bufferedReader(Charsets.US_ASCII)
					.use { it.readText().trim().split(' ').map(String::toInt) }
			assertEquals(95, widths.size)
			assertTrue(widths.all { it in 1..60 })
			val image =
				jar.getInputStream(jar.getJarEntry("startup-font.png")).use(ImageIO::read)
			assertEquals(1024, image.width)
			assertEquals(512, image.height)
			assertTrue(image.colorModel.hasAlpha())
			assertEquals(0, image.getRGB(0, 0) ushr 24)
			assertTrue((0 until image.height).any { y -> (0 until image.width).any { x -> image.getRGB(x, y) ushr 24 > 0 } })
		}
	}

	@Test
	fun bowBrandingIsPackagedWithTransparentBackgroundAndThemeColours() {
		JarFile(File(System.getProperty("artemis.agentJar"))).use { jar ->
			for ((name, size, colours) in listOf(
				Triple("artemis-mark.png", 720, 0xedece8 to 0xafa9ec),
				Triple("artemis-mark-light.png", 720, 0x292a2b to 0x7f77dd),
				Triple("artemis-mark-small.png", 96, 0xedece8 to 0xafa9ec),
			)) {
				val image = jar.getInputStream(jar.getJarEntry(name)).use(ImageIO::read)
				assertEquals(size, image.width)
				assertEquals(size, image.height)
				assertTrue(image.colorModel.hasAlpha())
				assertEquals(0, image.getRGB(0, 0) ushr 24)
				val opaque = (0 until image.height).flatMap { y ->
					(0 until image.width).map { x -> image.getRGB(x, y) }
				}.filter { it ushr 24 == 255 }.map { it and 0xffffff }.toSet()
				assertTrue("$name bow colour", colours.first in opaque)
				assertTrue("$name arrow colour", colours.second in opaque)
			}
		}
	}

	@Test
	fun shippedRendererDoesNotInitialiseDesktopFontsOrDependOnGameResources() {
		JarFile(File(System.getProperty("artemis.agentJar"))).use { jar ->
			val classes = jar.entries().asSequence().filter {
				it.name.startsWith("com/github/conditioner/artemis/loading/") && it.name.endsWith(".class")
			}.toList()
			assertTrue(classes.isNotEmpty())
			for (entry in classes) {
				val node = ClassNode()
				jar.getInputStream(entry).use { ClassReader(it).accept(node, 0) }
				val calls = node.methods.flatMap { it.instructions.toArray().filterIsInstance<MethodInsnNode>() }
				assertFalse(calls.any {
					it.owner.startsWith("net/minecraft/") || it.owner == "java/awt/Font" || it.name == "createGraphics"
				})
			}
		}
	}
}
