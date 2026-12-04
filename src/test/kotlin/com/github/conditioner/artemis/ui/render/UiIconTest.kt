package com.github.conditioner.artemis.ui.render

import java.io.File
import java.util.jar.JarFile
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiIconTest {
	@Test
	fun allBuiltInStableIdsSelectTheirOwnIcons() {
		// IDs from the feature declarations registered by ModRegistry.registerBuiltIns().
		val expected =
			linkedMapOf(
				"ArmorDisplay" to UiIcon.ARMOR,
				"CPSDisplay" to UiIcon.CPS,
				"FOVModifier" to UiIcon.FOV,
				"FPSDisplay" to UiIcon.FPS,
				"Coordinates" to UiIcon.GPS,
				"ItemPhysics" to UiIcon.ITEM_PHYSICS,
				"KeystrokesDisplay" to UiIcon.KEYSTROKES,
				"MouseDelayFix" to UiIcon.MOUSE_DELAY_FIX,
				"MouseStrokesDisplay" to UiIcon.MOUSE_STROKES,
				"OldAnimations" to UiIcon.OLD_ANIMATIONS,
				"Optimizations" to UiIcon.OPTIMIZATIONS,
				"PingDisplay" to UiIcon.PING,
				"PotionDisplay" to UiIcon.POTIONS,
				"ReachDisplay" to UiIcon.REACH,
				"ToggleSprintSneak" to UiIcon.TOGGLE_SPRINT,
				"WindowedFullscreen" to UiIcon.WINDOWED_FULLSCREEN,
			)
		assertEquals(16, expected.size)
		assertEquals(16, expected.values.toSet().size)
		expected.forEach { (id, icon) -> assertEquals(id, icon, UiIcon.forModule(id)) }
	}

	@Test
	fun unknownExternalModuleUsesGenericGridIcon() {
		assertEquals(UiIcon.MODULES_GRID, UiIcon.forModule("example.external.CustomModule"))
	}

	@Test
	fun shippedHudToolbarHasSeparateGreySlidersAndRedTrashArtwork() {
		JarFile(File(System.getProperty("artemis.agentJar"))).use { jar ->
			val entry = jar.getJarEntry("hud-editor-actions.png")
			assertNotNull(entry)
			val image = jar.getInputStream(entry!!).use { ImageIO.read(it) }
			assertEquals(192, image.width)
			assertEquals(96, image.height)
			for ((index, expected) in listOf(0xc4cbd2, 0xbd656e).withIndex()) {
				var transparent = 0
				var opaque = 0
				for (y in 0 until 96) for (x in index * 96 until (index + 1) * 96) {
					val pixel = image.getRGB(x, y)
					if (pixel ushr 24 == 0) transparent++
					if (pixel ushr 24 == 255) {
						assertEquals(expected, pixel and 0xffffff)
						opaque++
					}
				}
				assertTrue(transparent > 0)
				assertTrue(opaque > 0)
			}
		}
	}

	@Test
	fun shippedAtlasContainsTransparentAndOpaqueWhiteArtworkInEveryCell() {
		val artifact = System.getProperty("artemis.agentJar")
		assertNotNull("Gradle must provide the shipped agent artifact", artifact)
		JarFile(File(artifact!!)).use { jar ->
			val entry = jar.getJarEntry("module-icons.png")
			assertNotNull("Shipped agent is missing module-icons.png", entry)
			val image = jar.getInputStream(entry!!).use { ImageIO.read(it) }
			assertNotNull("Shipped icon atlas must decode with ImageIO", image)
			val atlas = image!!
			assertEquals(1920, atlas.width)
			assertEquals(96, atlas.height)
			assertEquals(20, UiIcon.entries.size)
			assertEquals(96.0, UiIcon.CELL_SIZE, 0.0)
			assertEquals("module-icons.png", UiIcon.RESOURCE)
			assertTrue("Atlas must preserve transparency", atlas.colorModel.hasAlpha())

			for (icon in UiIcon.entries) {
				var transparent = 0
				var opaqueWhite = 0
				for (y in 0 until 96) {
					for (x in icon.ordinal * 96 until (icon.ordinal + 1) * 96) {
						val pixel = atlas.getRGB(x, y)
						val alpha = pixel ushr 24
						if (alpha == 0) {
							transparent++
						} else {
							assertEquals(
								"$icon visible artwork at ($x, $y) must be white, not black",
								0xFFFFFF,
								pixel and 0xFFFFFF,
							)
							if (alpha == 255) opaqueWhite++
						}
					}
				}
				assertTrue("$icon must have a transparent background", transparent > 0)
				assertTrue("$icon must contain opaque visible white artwork", opaqueWhite > 0)
			}
		}
	}
}
