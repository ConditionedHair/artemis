package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.nametag.NametagStyle
import com.github.conditioner.artemis.platform.minecraft189.nametag.NativeNametagPolicy
import com.github.conditioner.artemis.platform.minecraft189.nametag.NativeNametagPolicy.Category
import org.junit.Assert.*
import org.junit.Test

class NativeNametagPolicyTest {
	@Test
	fun hiddenHudCategoriesAreIndependentAndHideAllWins() {
		for (category in Category.values()) {
			assertTrue(NativeNametagPolicy.visible(null, category, true))
			assertTrue(NativeNametagPolicy.visible(NametagStyle(), category, false))
			assertFalse(NativeNametagPolicy.visible(NametagStyle(), category, true))
			val style = when (category) {
				Category.PLAYER -> NametagStyle(showPlayersWithHiddenHud = true)
				Category.ARMOR_STAND -> NametagStyle(showArmorStandsWithHiddenHud = true)
				Category.OTHER -> NametagStyle(showOthersWithHiddenHud = true)
			}
			for (other in Category.values()) assertEquals(category == other, NativeNametagPolicy.visible(style, other, true))
			assertFalse(NativeNametagPolicy.visible(style.copy(hideAll = true), category, false))
			assertFalse(NativeNametagPolicy.visible(style.copy(hideAll = true), category, true))
		}
	}

	@Test
	fun selfIsThirdPersonOnlyExceptAnExplicitInventoryOptIn() {
		assertFalse(NativeNametagPolicy.selfVisible(null, true, false))
		assertFalse(NativeNametagPolicy.selfVisible(NametagStyle(), false, false))
		assertTrue(NativeNametagPolicy.selfVisible(NametagStyle(), true, false))
		assertFalse(NativeNametagPolicy.selfVisible(NametagStyle(), true, true))
		val inventory = NametagStyle(showSelf = false, showInInventory = true)
		assertTrue(NativeNametagPolicy.selfVisible(inventory, false, true))
		assertFalse(NativeNametagPolicy.selfVisible(inventory, true, false))
		assertFalse(NativeNametagPolicy.selfVisible(inventory.copy(hideAll = true), true, true))
	}

	@Test
	fun explicitColorPreservesFormattingAndResetsAtOriginalColorBoundaries() {
		val text = "§aGreen §lBold§cRed §oItalic§rReset"
		assertEquals(text, NativeNametagPolicy.text(text, false))
		assertEquals("§rGreen §lBold§rRed §oItalic§rReset", NativeNametagPolicy.text(text, true))
		assertEquals(0x80123456.toInt(), NativeNametagPolicy.textColor(0xff123456.toInt(), 0.5))
		assertEquals(4, NativeNametagPolicy.textColor(0xffffff, 0.001) ushr 24)
	}
}
