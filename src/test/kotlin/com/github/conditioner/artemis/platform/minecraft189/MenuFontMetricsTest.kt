package com.github.conditioner.artemis.platform.minecraft189

import java.awt.Color
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuFontMetricsTest {
	@Test
	fun measuresBundledProportionalGlyphsWithoutMinecraftOrDesktopFonts() {
		assertEquals(0, MenuFontMetrics.width(""))
		assertTrue(MenuFontMetrics.width("WWW") > MenuFontMetrics.width("iii"))
		val index = 'A'.code - 32
		assertEquals(ceil(MenuFontMetrics.advance(index) * 3).toInt(), MenuFontMetrics.width("AAA"))
		for (glyph in 0 until 95) {
			assertEquals(MenuFontMetrics.advance(glyph) / MenuFontMetrics.SCALE + 4, MenuFontMetrics.cellWidth(glyph).toDouble(), 0.00001)
			assertTrue(MenuFontMetrics.cellWidth(glyph) <= 64)
		}
	}

	@Test
	fun replacesUnsupportedCharactersAndKeepsFormattingOutOfMeasurements() {
		assertEquals(MenuFontMetrics.width("?"), MenuFontMetrics.width("\u2603"))
		assertEquals(MenuFontMetrics.width("Hello"), MenuFontMetrics.width("\u00a7aHe\u00a7lll\u00a7ro"))
		val formatting = mutableListOf<Int>()
		MenuFontMetrics.glyphs("\u00a7aA\u00a7lB\u00a7rC") { _, code -> formatting.add(code) }
		assertEquals(listOf(10, 10, -1), formatting)
		val base = Color(30, 40, 50, 90)
		assertEquals(base, MenuFontMetrics.color(-1, base))
		assertEquals(Color(85, 255, 85, 90), MenuFontMetrics.color(10, base))
	}
}
