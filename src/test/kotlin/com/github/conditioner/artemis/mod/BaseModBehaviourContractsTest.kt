package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.util.Collections
import org.junit.Assert.*
import org.junit.Test

class BaseModBehaviourContractsTest {
    @Test
    fun settingsCopyTheMapButRetainValueIdentity() {
        val position = ScreenPosition(0.25, 0.75, ScreenPosition.Anchor.CENTER)
        val defaults = hashMapOf<String, Any?>("position" to position, "enabled" to false)
        val settings = ModSettings(defaults)
        settings.set("enabled", true)
        assertEquals(false, defaults["enabled"])
        assertSame(position, settings.get("position", ScreenPosition::class.java))
        assertNotSame(defaults, settings.asMap())
    }

    @Test
    fun undeclaredSettingsCannotBeAddedBySet() {
        val settings = ModSettings(Collections.singletonMap("count", 3))
        settings.set("count", 7)
        settings.set("unknown", 9)
        assertEquals(7, settings.getInt("count"))
        assertNull(settings.get("unknown"))
        assertEquals(1, settings.asMap().size)
    }

    @Test(expected = ClassCastException::class)
    fun typedReadsDoNotSilentlyCoerceNumbers() {
        ModSettings(Collections.singletonMap("scale", 1)).getDouble("scale")
    }

    @Test(expected = UnsupportedOperationException::class)
    fun settingsViewsCannotBypassDeclaredKeyUpdates() {
        val settings = ModSettings(Collections.singletonMap("enabled", false))
        @Suppress("UNCHECKED_CAST") val view = settings.asMap() as MutableMap<String, Any?>
        view["unknown"] = true
    }

    @Test
    fun configurableModsCopyTheirLayoutAndDefaultToDisabled() {
        val layout = ArrayList<SettingsSection>()
        val mod = ConfigurableMod(emptyMap(), layout)
        assertFalse(mod.settings.getBoolean("enabled"))
        assertNotSame(layout, mod.settingsSections)
        try {
            @Suppress("UNCHECKED_CAST")
            val view = mod.settingsSections as MutableList<SettingsSection?>
            view.add(null)
            fail("Layout must not be structurally mutable")
        } catch (expected: UnsupportedOperationException) {
            assertTrue(layout.isEmpty())
        }
    }

    @Test
    fun explicitDefaultsOverrideTheBaseEnabledSetting() {
        val mod = ConfigurableMod(Collections.singletonMap("enabled", true), emptyList())
        assertTrue(mod.settings.getBoolean("enabled"))
        val replacement = ModSettings(Collections.singletonMap("enabled", false))
        mod.settings = replacement
        assertSame(replacement, mod.settings)
    }

    @Test
    fun hudDefaultsHaveIndependentMutablePositions() {
        val first = TestHud(emptyMap())
        val second = TestHud(emptyMap())
        val firstPosition = first.settings.get("position", ScreenPosition::class.java)
        val secondPosition = second.settings.get("position", ScreenPosition::class.java)
        assertNotSame(firstPosition, secondPosition)
        firstPosition.x = 0.5
        assertEquals(0.0, secondPosition.x, 0.0)
        assertEquals(ScreenPosition.Anchor.TOP_LEFT, secondPosition.anchor)
        assertEquals(1.0, first.settings.getDouble("scale"), 0.0)
    }

    @Test
    fun hudSpecificDefaultsOverridePositionAndScale() {
        val position = ScreenPosition(0.5, 0.5, ScreenPosition.Anchor.CENTER)
        val defaults = hashMapOf<String, Any?>("position" to position, "scale" to 2.0)
        val mod = TestHud(defaults)
        assertSame(position, mod.settings.get("position"))
        assertEquals(2.0, mod.settings.getDouble("scale"), 0.0)
    }

    @Test
    fun anchorsMatchOnlyExactPredefinedOffsets() {
        for (anchor in ScreenPosition.Anchor.values()) {
            assertSame(anchor, ScreenPosition.Anchor.getAnchor(anchor.xOffset, anchor.yOffset))
        }
        assertNull(ScreenPosition.Anchor.getAnchor(0.25, 0.5))
        assertNull(ScreenPosition.Anchor.getAnchor(Double.NaN, 0.0))
    }

    @Test
    fun screenPositionExposesMutableCoordinatesAndReadOnlyAnchor() {
        val position = ScreenPosition(0.25, 0.75, ScreenPosition.Anchor.CENTER)
        assertEquals(0.25, position.x, 0.0)
        assertEquals(0.75, position.y, 0.0)
        assertSame(ScreenPosition.Anchor.CENTER, position.anchor)

        position.x = -0.125
        position.y = 1.25
        assertEquals(-0.125, position.x, 0.0)
        assertEquals(1.25, position.y, 0.0)
        assertSame(ScreenPosition.Anchor.CENTER, position.anchor)
        assertFalse(ScreenPosition::class.java.methods.any { it.name == "setAnchor" })
    }

    private class TestHud(defaults: Map<String, Any?>) : HudMod(defaults, emptyList()) {
        override fun buildContent(group: ElementGroup) {}

        override val width = 20.0

        override val height = 10.0
    }
}
