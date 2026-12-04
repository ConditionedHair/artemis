package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import org.junit.Assert.*
import org.junit.Test

class HudPreviewTest {
    @Test
    fun overlaySelectsEditorPreviewBeforeMeasuringAndClearsItOnExit() {
        val measurements = mutableListOf<Boolean>()
        val hud =
            object : HudMod(emptyMap(), emptyList()) {
                override val width: Double
                    get() {
                        measurements += showPreview
                        return 0.0
                    }

                override val height = 0.0

                override fun buildContent(group: ElementGroup) {
                    error("Empty HUD must not render")
                }
            }
        hud.settings["enabled"] = true
        val field = ModRegistry::class.java.getDeclaredField("mods").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val mods = field.get(ModRegistry) as MutableList<LoadedMod<out Mod>>
        val previous = mods.toList()
        val editor = HudEditorScreen(emptyList())
        try {
            mods.clear()
            mods +=
                object : LoadedMod<HudMod> {
                    override val mod = hud
                    override val id = "preview-fixture"
                    override val displayName = "Preview"
                    override val supportedVersions = arrayOf("1.8.9")
                }
            val overlay = HudOverlayScreen()
            ScreenController.show(editor)
            overlay.renderScreen()
            assertEquals(listOf(true), measurements)
            ScreenController.close(editor)
            overlay.renderScreen()
            assertEquals(listOf(true, false), measurements)
        } finally {
            ScreenController.close(editor)
            mods.clear()
            mods.addAll(previous)
        }
    }

    @Test
    fun emptyHudCannotStartResizeOrContaminateSavedPosition() {
        val hud = EmptyHud()
        hud.settings["enabled"] = true
        val editor = HudEditorScreen(listOf(hud))
        editor.mouseClicked(0, 0.0, 0.0)
        val dragged =
            HudEditorScreen::class.java.getDeclaredField("draggedMod").apply { isAccessible = true }
        assertNull(dragged.get(editor))
        assertFalse(HudEditorScreen.hasContent(hud))
        assertFiniteSettings(hud)
    }

    @Test
    fun hudDisappearingDuringDragCancelsBeforeResizeMath() {
        val hud = EmptyHud()
        hud.settings["enabled"] = true
        val editor = HudEditorScreen(listOf(hud))
        val dragged =
            HudEditorScreen::class.java.getDeclaredField("draggedMod").apply { isAccessible = true }
        dragged.set(editor, hud)
        val update =
            HudEditorScreen::class.java.getDeclaredMethod("updateDraggedModule").apply {
                isAccessible = true
            }
        update.invoke(editor)
        assertNull(dragged.get(editor))
        assertFiniteSettings(hud)
    }

    private fun assertFiniteSettings(hud: HudMod) {
        assertEquals(1.0, hud.settings.getDouble("scale"), 0.0)
        val position = hud.settings.get("position", ScreenPosition::class.java)
        assertTrue(position.x.isFinite() && position.y.isFinite())
    }

    private class EmptyHud : HudMod(emptyMap(), emptyList()) {
        override val width = 0.0
        override val height = 0.0

        override fun buildContent(group: ElementGroup) {}
    }
}
