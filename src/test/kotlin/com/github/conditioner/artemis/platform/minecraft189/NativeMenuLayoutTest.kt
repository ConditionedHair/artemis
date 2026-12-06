package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.minecraft189.ui.NativeButtonTheme
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuLayout
import com.github.conditioner.artemis.ui.retained.Theme
import org.junit.Assert.*
import org.junit.Test

class NativeMenuLayoutTest {
	@Test
	fun centersEveryNativeActionWithoutOverlappingAtSupportedGuiScales() {
		for (ids in listOf(listOf(1, 2, 14, 0, 4, 5), listOf(11, 12, 0, 4, 5), listOf(1, 2, 14, 99, 0, 4, 5))) {
			for ((width, height) in listOf(64 to 48, 80 to 60, 160 to 90, 160 to 120, 320 to 240, 427 to 240, 480 to 340, 960 to 540, 1920 to 1080)) {
				val layout = NativeMenuLayout.arrange(width, height, ids)
				assertEquals(width / 2.0, layout.center, 0.0)
				assertTrue(layout.top >= 0)
				assertEquals(ids.indices.toSet(), layout.buttons.map { it.index }.toSet())
				for (button in layout.buttons) {
					val utilityButton = ids[button.index] in listOf(0, 5, 4)
					assertEquals(((if (utilityButton) 32 else 36) * layout.scale).toInt().coerceAtLeast(1), button.height)
					if (utilityButton) assertEquals(button.width, button.height)
					assertTrue(button.width > 0 && button.x >= 0 && button.y >= 0)
					assertTrue(button.x + button.width <= width && button.y + button.height <= height)
					for (other in layout.buttons.filterNot { it === button }) {
						assertFalse(button.x < other.x + other.width && button.x + button.width > other.x && button.y < other.y + other.height && button.y + button.height > other.y)
					}
				}
				val utility = listOf(0, 5, 4).map { id -> layout.buttons.single { ids[it.index] == id } }
				assertTrue(utility.zipWithNext().all { (left, right) -> left.x < right.x && left.y == right.y })
			}
		}
	}

	@Test
	fun separatesTheBowHeroFromTheNativePlayPanel() {
		val layout = NativeMenuLayout.arrange(427, 240, listOf(1, 2, 14, 0, 4, 5))
		val primary = layout.buttons.take(layout.primaryCount)
		assertEquals(3, primary.size)
		assertTrue(primary.all { it.x > layout.center })
		assertTrue(primary.all { it.width > 120 })
		val utilities = layout.buttons.drop(layout.primaryCount)
		assertTrue(utilities.all { it.x > layout.center && it.width == it.height })
		assertTrue(utilities.last().x + utilities.last().width <= primary.first().x + primary.first().width + 1)
	}

	@Test
	fun retainsPrimaryOrderAndReservesSpaceForNativeGraphicsWarnings() {
		for (ids in listOf(listOf(1, 2, 14, 0, 4, 5), listOf(11, 12, 0, 4, 5))) {
			for ((width, height) in listOf(64 to 48, 80 to 60, 160 to 90, 160 to 120, 320 to 240, 427 to 240, 480 to 340)) {
				val layout = NativeMenuLayout.arrange(width, height, ids)
				val primary = layout.buttons.filter { ids[it.index] !in listOf(0, 4, 5) }
				assertTrue(primary.zipWithNext().all { (first, second) -> first.y < second.y })
				assertEquals(ids.filterNot { it in listOf(0, 4, 5) }, primary.map { ids[it.index] })
				// Native warning lines stay 12px high at firstButton.y - 24 / -12, plus their
				// unscaled 2px backdrop. The layout reserves that fixed 32px band above the
				// primary stack, in addition to the scaled art offset.
				assertEquals(
					"Warning band missing at ${width}x$height",
					90.0 * layout.scale + 32.0,
					(primary.first().y - layout.top).toDouble(),
					1.0,
				)
			}
		}
	}

	@Test
	fun disabledButtonStateWinsOverHoverAndSharesRetainedThemeTokens() {
		val idle = NativeButtonTheme.colors(true, false)
		assertEquals(Theme.control, idle.surface)
		assertEquals(Theme.border, idle.border)
		assertEquals(Theme.text, idle.text)
		val hover = NativeButtonTheme.colors(true, true)
		assertEquals(Theme.hover, hover.surface)
		assertEquals(Theme.accent, hover.border)
		assertEquals(NativeButtonTheme.colors(false, false), NativeButtonTheme.colors(false, true))
		assertEquals(Theme.muted, NativeButtonTheme.colors(false, true).text)
	}

	@Test
	fun nativeCaptionsUseVanillaFontWhenTheAtlasCannotRepresentTheirLanguage() {
		assertTrue(MenuFontMetrics.supports("Singleplayer"))
		assertTrue(MenuFontMetrics.supports("\u00a7aOptions\u00a7r..."))
		assertFalse(MenuFontMetrics.supports("Fran\u00e7ais"))
		assertFalse(MenuFontMetrics.supports("\u65e5\u672c\u8a9e"))
		assertFalse(MenuFontMetrics.supports("\u0420\u0443\u0441\u0441\u043a\u0438\u0439"))
		assertFalse(MenuFontMetrics.supports("trailing \u00a7"))
	}
}
