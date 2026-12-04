package com.github.conditioner.artemis.feature.keystrokes

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class KeystrokesLayoutTest {
    @Test
    fun defaultsPreserveArtemisGeometryAndColors() {
        val defaults = KeystrokesHud.createDefaultSettings()
        assertEquals(0.0, defaults["keyradius"])
        assertEquals(3.0, defaults["keygap"])
        assertEquals(50, defaults["backgroundalpha"])
        assertEquals(Color.WHITE, defaults["keypresscolor"])
        assertEquals(
            listOf(KeystrokesLayout.Row.MOVEMENT),
            KeystrokesLayout.Row.values().filter { defaults[it.name] == 1 },
        )
        val tiles = KeystrokesLayout.tiles(listOf(KeystrokesLayout.Row.MOVEMENT), 3.0, 18.0)
        assertEquals(listOf(21.0, 0.0, 21.0, 42.0), tiles.map { it.x })
        assertEquals(listOf(0.0, 21.0, 21.0, 21.0), tiles.map { it.y })
        assertTrue(tiles.all { it.width == 18.0 && it.height == 18.0 })
    }

    @Test
    fun originalFullLayoutRemainsAvailable() {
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
        assertEquals(42.0, tiles[4].y, 0.0)
        assertEquals(60.0, tiles[4].width, 0.0)
        assertEquals(63.0, tiles[5].y, 0.0)
        assertEquals(28.5, tiles[5].width, 0.0)
        assertEquals(31.5, tiles[6].x, 0.0)
    }

    @Test
    fun rowsCanBeHiddenReorderedAndUsedAlone() {
        for (row in KeystrokesLayout.Row.values()) {
            val tiles = KeystrokesLayout.tiles(listOf(row), 0.0, 4.0)
            assertEquals(0.0, tiles.first().y, 0.0)
            assertEquals(54.0, tiles.maxOf { it.x + it.width }, 0.0)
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
        assertEquals(23.0, tiles[1].y, 0.0)
        assertEquals(38.0, tiles[2].y, 0.0)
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
