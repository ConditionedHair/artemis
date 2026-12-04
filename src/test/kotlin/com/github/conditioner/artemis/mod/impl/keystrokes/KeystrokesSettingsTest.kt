package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Row
import com.github.conditioner.artemis.ui.retained.Toggle
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Test

class KeystrokesSettingsTest {
	@Test
	fun rowTogglesAndReorderingWriteImmediatelyWithoutDuplicateRows() {
		val hud = KeystrokesHud()
		val control = KeystrokesRowsControl().createView(hud, 400.0) as Column
		val slots = control.children.map { it as Row }
		fun toggle(index: Int) = slots[index].children[0] as Toggle
		toggle(2).onCheckedChange(false)
		assertEquals(0, hud.settings.getInt("MOUSE"))
		toggle(2).onCheckedChange(true)
		assertEquals(1, hud.settings.getInt("MOUSE"))
		(slots[2].children[1] as Button).onClick()
		assertEquals("MOVEMENT,MOUSE,SPACEBAR,SPRINT,SNEAK", hud.settings["roworder"])
		toggle(1).onCheckedChange(false)
		assertEquals(0, hud.settings.getInt("MOUSE"))
		assertEquals(1, hud.settings.getInt("SPACEBAR"))
		assertFalse(slots.first().children[1].enabled)
		assertFalse(slots.last().children[2].enabled)
	}

	@Test
	fun boundsReflectSettingsImmediatelyIncludingEmptyLayout() {
		val hud = KeystrokesHud()
		assertEquals(52.0, hud.width, 0.0)
		assertEquals(65.0, hud.height, 0.0)
		hud.settings["SPACEBAR"] = 0
		hud.settings["MOUSE"] = 0
		assertEquals(34.0, hud.height, 0.0)
		hud.settings["SPACEBAR"] = 1
		hud.settings["MOUSE"] = 1
		assertEquals(65.0, hud.height, 0.0)
		hud.settings["keygap"] = 0.0
		assertEquals(48.0, hud.width, 0.0)
		assertEquals(59.0, hud.height, 0.0)
		for (row in KeystrokesLayout.Row.values()) hud.settings[row.name] = 0
		assertEquals(0.0, hud.width, 0.0)
		assertEquals(0.0, hud.height, 0.0)
	}

	@Test
	fun shippedHudConstructsWithRelocatedDependenciesAndWithoutMinecraft() {
		val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
		URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
			val type =
				loader.loadClass("com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesHud")
			val hud = type.getConstructor().newInstance()
			assertEquals(52.0, type.getMethod("getWidth").invoke(hud))
			assertEquals(65.0, type.getMethod("getHeight").invoke(hud))
		}
	}
}
