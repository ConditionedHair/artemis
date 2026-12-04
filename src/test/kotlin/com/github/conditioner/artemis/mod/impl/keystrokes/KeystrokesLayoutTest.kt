package com.github.conditioner.artemis.mod.impl.keystrokes

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class KeystrokesLayoutTest {
	@Test
	fun defaultsMatchEvergreenGeometryAndColors() {
		val defaults = KeystrokesHud.createDefaultSettings()
		assertEquals(4.0, defaults["keyRadius"])
		assertEquals(2.0, defaults["keyGap"])
		assertEquals(11.0, defaults["spaceHeight"])
		assertEquals(11.0, defaults["spaceLineWidth"])
		assertEquals(1.0, defaults["spaceLineThickness"])
		for ((prefix, color, alpha) in
		listOf(
			Triple("key", Color.WHITE, 255),
			Triple("keyPress", Color.BLACK, 255),
			Triple("background", Color.BLACK, 128),
			Triple("backgroundPress", Color.WHITE, 255),
		)) {
			assertEquals(color, defaults["${prefix}Color"])
			assertEquals(alpha, defaults["${prefix}Alpha"])
			assertEquals(false, defaults["${prefix}Chroma"])
		}
		val rows =
			KeystrokesLayout.order(defaults["rowOrder"] as String).filter { defaults[it.settingKey] == 1 }
		assertEquals(
			listOf(
				KeystrokesLayout.Row.MOVEMENT,
				KeystrokesLayout.Row.SPACEBAR,
				KeystrokesLayout.Row.MOUSE,
			),
			rows,
		)
		val tiles =
			KeystrokesLayout.tiles(
				rows,
				defaults["keyGap"] as Double,
				defaults["spaceHeight"] as Double,
			)
		assertEquals(listOf(18.0, 0.0, 18.0, 36.0), tiles.take(4).map { it.x })
		assertEquals(listOf(0.0, 18.0, 18.0, 18.0), tiles.take(4).map { it.y })
		assertTrue(tiles.take(4).all { it.width == 16.0 && it.height == 16.0 })
		assertEquals(
			KeystrokesLayout.Tile(KeyBindingAccess.Keybind.JUMP, 0.0, 36.0, 52.0, 11.0),
			tiles[4],
		)
		assertEquals(
			KeystrokesLayout.Tile(KeyBindingAccess.Keybind.ATTACK, 0.0, 49.0, 25.0, 16.0),
			tiles[5],
		)
		assertEquals(
			KeystrokesLayout.Tile(KeyBindingAccess.Keybind.USE, 27.0, 49.0, 25.0, 16.0),
			tiles[6],
		)
	}

	@Test
	fun customGapAndSpacebarHeightRemainAvailable() {
		val tiles =
			KeystrokesLayout.tiles(
				listOf(
					KeystrokesLayout.Row.MOVEMENT,
					KeystrokesLayout.Row.SPACEBAR,
					KeystrokesLayout.Row.MOUSE,
				),
				3.0,
				18.0,
			)
		assertEquals(7, tiles.size)
		assertEquals(38.0, tiles[4].y, 0.0)
		assertEquals(54.0, tiles[4].width, 0.0)
		assertEquals(59.0, tiles[5].y, 0.0)
		assertEquals(25.5, tiles[5].width, 0.0)
		assertEquals(28.5, tiles[6].x, 0.0)
	}

	@Test
	fun rowsCanBeHiddenReorderedAndUsedAlone() {
		for (row in KeystrokesLayout.Row.values()) {
			val tiles = KeystrokesLayout.tiles(listOf(row), 0.0, 4.0)
			assertEquals(0.0, tiles.first().y, 0.0)
			assertEquals(48.0, tiles.maxOf { it.x + it.width }, 0.0)
		}
		val tiles =
			KeystrokesLayout.tiles(
				listOf(
					KeystrokesLayout.Row.SNEAK,
					KeystrokesLayout.Row.SPACEBAR,
					KeystrokesLayout.Row.MOVEMENT,
				),
				5.0,
				10.0,
			)
		assertEquals(KeyBindingAccess.Keybind.SNEAK, tiles[0].key)
		assertEquals(21.0, tiles[1].y, 0.0)
		assertEquals(36.0, tiles[2].y, 0.0)
		assertTrue(KeystrokesLayout.tiles(emptyList(), 3.0, 18.0).isEmpty())
	}

	@Test
	fun storedOrderIsNormalizedWithoutDuplicatesOrUnknownRows() {
		val order = KeystrokesLayout.order("SNEAK,SNEAK,invalid,MOUSE")
		assertEquals(KeystrokesLayout.Row.SNEAK, order.first())
		assertEquals(KeystrokesLayout.Row.MOUSE, order[1])
		assertEquals(5, order.size)
		assertEquals(5, order.toSet().size)
	}

	@Test
	fun defaultFadesAnimateBackgroundFor75msButSwitchTextImmediately() {
		val defaults = KeystrokesHud.createDefaultSettings()
		assertEquals(75.0, defaults["bgFadeIn"])
		assertEquals(75.0, defaults["bgFadeOut"])
		assertEquals(0.0, defaults["textFadeIn"])
		assertEquals(0.0, defaults["textFadeOut"])
		val fade = KeyFade()
		fun update(pressed: Boolean, now: Long) =
			fade.update(
				pressed,
				now,
				defaults["bgFadeIn"] as Double,
				defaults["bgFadeOut"] as Double,
				defaults["textFadeIn"] as Double,
				defaults["textFadeOut"] as Double,
			)
		update(false, 0)
		update(true, 37_500_000)
		assertEquals(0.5, fade.background, 0.0)
		assertEquals(1.0, fade.text, 0.0)
		update(true, 75_000_000)
		assertEquals(1.0, fade.background, 0.0)
		update(false, 112_500_000)
		assertEquals(0.5, fade.background, 0.0)
		assertEquals(0.0, fade.text, 0.0)
		update(false, 150_000_000)
		assertEquals(0.0, fade.background, 0.0)
	}

	@Test
	fun fadesHaveIndependentTimingsAndReverseWithoutJumps() {
		val fade = KeyFade()
		fade.update(false, 0, 100.0, 200.0, 50.0, 0.0)
		fade.update(true, 50_000_000, 100.0, 200.0, 50.0, 0.0)
		assertEquals(0.5, fade.background, 0.0)
		assertEquals(1.0, fade.text, 0.0)
		fade.update(false, 100_000_000, 100.0, 200.0, 50.0, 0.0)
		assertEquals(0.25, fade.background, 0.0)
		assertEquals(0.0, fade.text, 0.0)
		fade.update(false, 1_000_000_000, 100.0, 200.0, 50.0, 0.0)
		assertEquals(0.0, fade.background, 0.0)
	}

	@Test
	fun instantaneousFadesAndClockRegressionAreSafe() {
		assertEquals(1.0, KeyFade.step(0.0, true, 0.0, 0.0), 0.0)
		assertEquals(0.0, KeyFade.step(1.0, false, 0.0, 0.0), 0.0)
		assertEquals(0.5, KeyFade.step(0.5, true, -10.0, 100.0), 0.0)
		assertEquals(1.0, KeyFade.step(0.5, true, 1000.0, 100.0), 0.0)
	}

	@Test
	fun colorFadeIncludesAlphaAndBothEndpoints() {
		val from = Color(0, 20, 100, 50)
		val to = Color(200, 100, 0, 250)
		assertEquals(from, KeystrokeTile.blend(from, to, -1.0))
		assertEquals(to, KeystrokeTile.blend(from, to, 2.0))
		assertEquals(Color(100, 60, 50, 150), KeystrokeTile.blend(from, to, 0.5))
	}
}
