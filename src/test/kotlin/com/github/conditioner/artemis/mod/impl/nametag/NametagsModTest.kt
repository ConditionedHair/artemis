package com.github.conditioner.artemis.mod.impl.nametag

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class NametagsModTest {
	@Test
	fun `disabled mod leaves native rendering alone`() {
		val mod = NametagsMod()
		assertNull(NametagsMod.currentStyle())
		mod.settings["enabled"] = true
		assertEquals(mod.style(), NametagsMod.currentStyle())
		mod.settings["enabled"] = false
		assertNull(NametagsMod.currentStyle())
	}

	@Test
	fun `defaults keep vanilla appearance but allow third person self label`() {
		val style = NametagsMod().style()
		assertEquals(1.0, style.scale, 0.0)
		assertEquals(0.0, style.verticalOffset, 0.0)
		assertTrue(style.background)
		assertEquals(64 / 255.0, style.backgroundAlpha, 0.0)
		assertFalse(style.customTextColor)
		assertFalse(style.textShadow)
		assertTrue(style.showSelf)
		assertFalse(style.showInInventory)
		assertFalse(style.hideAll)
		assertFalse(style.showPlayersWithHiddenHud)
		assertFalse(style.showArmorStandsWithHiddenHud)
		assertFalse(style.showOthersWithHiddenHud)
	}

	@Test
	fun `render boundary clamps numbers and opacity`() {
		val mod = NametagsMod()
		mod.settings["scale"] = 10.0
		mod.settings["verticalOffset"] = -100.0
		mod.settings["padding"] = Double.NaN
		mod.settings["cornerRadius"] = Double.POSITIVE_INFINITY
		mod.settings["textAlpha"] = -1
		mod.settings["backgroundAlpha"] = 300
		val style = mod.style()
		assertEquals(1.0, style.scale, 0.0)
		assertEquals(-1.0, style.verticalOffset, 0.0)
		assertEquals(1.0, style.padding, 0.0)
		assertEquals(0.0, style.cornerRadius, 0.0)
		assertEquals(0.0, style.textAlpha, 0.0)
		assertEquals(1.0, style.backgroundAlpha, 0.0)
	}

	@Test
	fun `styling and visibility settings are independent`() {
		val mod = NametagsMod()
		mod.settings["textColor"] = Color.RED
		mod.settings["backgroundColor"] = Color.BLUE
		mod.settings["showPlayersWithHiddenHud"] = true
		mod.settings["showInInventory"] = true
		mod.settings["showSelf"] = false
		val style = mod.style()
		assertEquals(Color.RED, style.textColor)
		assertEquals(Color.BLUE, style.backgroundColor)
		assertTrue(style.showPlayersWithHiddenHud)
		assertFalse(style.showArmorStandsWithHiddenHud)
		assertFalse(style.showOthersWithHiddenHud)
		assertTrue(style.showInInventory)
		assertFalse(style.showSelf)
		assertFalse(style.customTextColor)
	}
}
