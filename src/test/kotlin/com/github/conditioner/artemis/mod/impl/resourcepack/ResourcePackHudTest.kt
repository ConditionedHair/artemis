package com.github.conditioner.artemis.mod.impl.resourcepack

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.withDisplay
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class ResourcePackHudTest {
	@Test fun wrapsWordsParagraphsAndLongTokens() {
		fun wrap(text: String) = wrapPackDescription(text, 5.0) { it.length.toDouble() }
		assertEquals(listOf("hello", "world"), wrap("hello world"))
		assertEquals(listOf("abcde", "fgh"), wrap("abcdefgh"))
		assertEquals(listOf("a", "", "b"), wrap("a\n\nb"))
		assertEquals(listOf(""), wrap(""))
		assertEquals(listOf("a b"), wrap(" a   b "))
		assertEquals(listOf("a", "b"), wrap("a\r\nb"))
	}

	@Test fun defaultCardReservesSquareIconAndContentFitsBounds() = withHud { hud ->
		hud.beginRender()
		assertEquals("ResourcePackDisplay", hud.id)
		assertTrue(hud.settings.getBoolean("ignoreOverlay"))
		assertFalse(hud.settings.getBoolean("enabled"))
		assertEquals(40.0, hud.height, 0.0)
		val rows = content(hud).filterIsInstance<MultiTextElement>()
		assertEquals(listOf("Default", "The classic Minecraft", "experience."), rows.map { it.text })
		assertEquals(170.0, hud.width, 0.0)
	}

	@Test fun previewDoesNotReplaceLivePackAndLongDescriptionsGrowCard() = withHud { hud ->
		ResourcePackHud::class.java.getDeclaredField("current").apply { isAccessible = true }
			.set(hud, ResourcePackInfo("My Pack", "a\nb\nc\nd\ne", "pack-icon"))
		assertEquals(67.0, hud.height, 0.0)
		assertEquals("My Pack", content(hud).filterIsInstance<MultiTextElement>().first().text)
		hud.showPreview = true
		hud.beginRender()
		assertEquals("Default", content(hud).filterIsInstance<MultiTextElement>().first().text)
		assertTrue(content(hud).any { it.localName == "icon" })
		hud.showPreview = false
		assertEquals("My Pack", content(hud).filterIsInstance<MultiTextElement>().first().text)
	}

	@Test fun fallbackPlatformClearsOldPack() = withHud { hud ->
		ResourcePackHud::class.java.getDeclaredField("current").apply { isAccessible = true }
			.set(hud, ResourcePackInfo("Old", "old"))
		hud.beginRender()
		assertEquals("Default", content(hud).filterIsInstance<MultiTextElement>().first().text)
	}

	@Test fun enabledHudRefreshesOnTicksAfterFirstRender() = withHud { hud ->
		ResourcePackHud::class.java.getDeclaredField("current").apply { isAccessible = true }
			.set(hud, ResourcePackInfo("Old", "old"))
		hud.settings["enabled"] = true
		EventManager.call(TickEvent())
		assertEquals("Default", content(hud).filterIsInstance<MultiTextElement>().first().text)
	}

	@Test fun wrappingCarriesColorsBoldAndResetsIntoMeasuredContinuations() {
		fun measure(text: String): Double {
			var bold = false
			var width = 0.0
			var index = 0
			while (index < text.length) {
				if (text[index] == '§' && index + 1 < text.length) {
					val code = text[index + 1]
					if (code == 'l') bold = true
					else if (code in "0123456789abcdefr") bold = false
					index += 2
				} else {
					width += if (bold) 2 else 1
					index++
				}
			}
			return width
		}
		fun wrap(text: String) = wrapPackDescription(text, 5.0, ::measure)
		assertEquals(listOf("§ahello", "§aworld"), wrap("§ahello world"))
		assertEquals(listOf("§lab", "§lcd", "§le"), wrap("§labcde"))
		assertEquals(listOf("§lab", "§l§rcdef"), wrap("§lab §rcdef"))
		assertEquals(listOf("§a§lab", "§a§l", "§a§lcd"), wrap("§a§lab\n\ncd"))
	}

	private fun withHud(test: (ResourcePackHud) -> Unit) = withDisplay {
		val hud = ResourcePackHud()
		try { test(hud) } finally { EventManager.unregister(hud) }
	}

	private fun content(hud: ResourcePackHud) = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		.also(hud::buildContent).updateAllChildren()
}
