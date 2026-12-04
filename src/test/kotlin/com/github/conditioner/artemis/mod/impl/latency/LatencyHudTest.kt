package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.withDisplay
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class LatencyHudTest {
	@Test fun referenceDefaultsKeepExistingIdentityAndIndependentSettings() {
		val hud = LatencyHud()
		val other = LatencyHud()
		try {
			assertEquals("PingDisplay", hud.id)
			assertEquals("#pingms", hud.settings.get("format", String::class.java))
			assertEquals(1000.0, hud.settings.getDouble("updateRate"), 0.0)
			assertTrue(hud.settings.getBoolean("showInSinglePlayer"))
			assertFalse(hud.settings.getBoolean("colorByValue"))
			hud.settings["format"] = "Ping: #ping"
			assertEquals("#pingms", other.settings.get("format", String::class.java))
		} finally {
			EventManager.unregister(hud)
			EventManager.unregister(other)
		}
	}

	@Test fun unsupportedContextIsSafeAndEditorShowsUnknownValues() = withDisplay { display ->
		val hud = LatencyHud()
		try {
			hud.settings["enabled"] = true
			hud.updatePing(TickEvent())
			hud.showPreview = true
			assertEquals(display.font.getStringWidth("-1ms") + 8.0, hud.width, 0.0)
			assertEquals(17.0, hud.height, 0.0)
			val group = group()
			hud.buildContent(group)
			assertTrue(group.updateAllChildren().any { it.localName == "ping" })
		} finally {
			EventManager.unregister(hud)
		}
	}

	@Test fun singleplayerCanHideBackgroundAndValueButEditorStillShowsBoth() = withDisplay { display ->
		val hud = LatencyHud()
		try {
			// Isolate presentation without booting Minecraft's singleton or a world.
			LatencyHud::class.java.getDeclaredField("singleplayer").apply { isAccessible = true }.setBoolean(hud, true)
			assertEquals(display.font.getStringWidth("0ms") + 8.0, hud.width, 0.0)
			hud.settings["showInSinglePlayer"] = false
			val hidden = group()
			hud.buildContent(hidden)
			assertTrue(hidden.updateAllChildren().isEmpty())
			hud.showPreview = true
			val preview = group()
			hud.buildContent(preview)
			val elements = preview.updateAllChildren()
			assertTrue(elements.any { it.localName == "bg" })
			assertTrue(elements.any { it.localName == "ping" })
			assertEquals(display.font.getStringWidth("-1ms") + 8.0, hud.width, 0.0)
		} finally {
			EventManager.unregister(hud)
		}
	}

	private fun group() = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
}
