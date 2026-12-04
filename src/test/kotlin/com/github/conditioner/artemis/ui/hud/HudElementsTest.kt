package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.ChromaTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

/** Pure HUD construction contracts, without starting Minecraft or rendering GL. */
class HudElementsTest {
	@Test
	fun plainTextKeepsLabelCoordinatesIdAndConfiguredAlpha() {
		val settings = textSettings(false)
		val text = HudElements.text(settings, "durability", "42%", 21.0, 37.0, "value")
		assertTrue(text is TextElement)
		assertEquals("42%", text.text)
		val drawable = text as DrawableElement
		assertEquals("durability", drawable.localName)
		assertEquals(21.0, drawable.left, 0.0)
		assertEquals(37.0, drawable.top, 0.0)
		assertEquals(Color(10, 20, 30, 73), drawable.color)
	}

	@Test
	fun chromaTextKeepsLabelCoordinatesIdAlphaAndCycle() {
		val text = HudElements.text(textSettings(true), "gps", "-6", 3.0, 13.0, "value")
		assertTrue(text is ChromaTextElement)
		assertEquals("-6", text.text)
		val drawable = text as DrawableElement
		assertEquals("gps", drawable.localName)
		assertEquals(3.0, drawable.left, 0.0)
		assertEquals(13.0, drawable.top, 0.0)
		val transparency = ChromaTextElement::class.java.getDeclaredField("transparency")
		transparency.isAccessible = true
		assertEquals(73, transparency.getInt(text))
		val cycleTime = ChromaTextElement::class.java.getDeclaredField("cycleTime")
		cycleTime.isAccessible = true
		assertEquals(4000, cycleTime.getInt(text))
	}

	@Test
	fun backgroundUsesHudDimensionsAndConfiguredAlpha() {
		val defaults =
			hashMapOf<String, Any?>(
				"backgroundcolor" to Color(4, 5, 6, 7),
				"backgroundalpha" to 80,
				"backgroundchroma" to false,
			)
		val hud = FixedSizeHud(defaults)
		val group = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		HudElements.addBackground(hud, group)
		val background = group.updateAllChildren().single { it.localName == "bg" }
		assertTrue(background is RoundedRectangleElement)
		assertEquals("bg", background.localName)
		assertEquals(60.0, background.width, 0.0)
		assertEquals(35.0, background.height, 0.0)
		assertEquals(Color(4, 5, 6, 80), background.color)
	}

	@Test
	fun zeroRadiusPreservesSquareBackgrounds() {
		val hud = FixedSizeHud(hashMapOf(
			"backgroundcolor" to Color.BLACK,
			"backgroundalpha" to 50,
			"backgroundchroma" to false,
			"backgroundradius" to 0.0,
		))
		val group = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		HudElements.addBackground(hud, group)
		assertTrue(group.updateAllChildren().single() is RectangleElement)
	}

	@Test
	fun alphaReplacementDoesNotMutateOriginalColor() {
		val original = Color(1, 2, 3, 4)
		assertEquals(Color(1, 2, 3, 90), HudElements.withAlpha(original, 90))
		assertEquals(4, original.alpha)
	}

	@Test
	fun chromaKeepsExplicitAlpha() {
		assertEquals(41, HudElements.chroma(-20.0, 15.0, 41, 4000).alpha)
	}

	private fun textSettings(chroma: Boolean) =
		ModSettings(
			hashMapOf<String, Any?>(
				"valuecolor" to Color(10, 20, 30, 99),
				"valuealpha" to 73,
				"valuechroma" to chroma,
			)
		)

	private class FixedSizeHud(defaults: HashMap<String, Any?>) : HudMod(defaults, emptyList()) {
		override fun buildContent(group: ElementGroup) {}

		override val width = 60.0

		override val height = 35.0
	}
}
