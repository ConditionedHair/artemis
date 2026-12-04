package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Renders enabled HUD modules, using preview content while the position editor is open. */
open class HudOverlayScreen : Screen(false) {
    override fun renderScreen() {
        val editingLayout = ScreenController.isScreenOpen(HudEditorScreen::class.java)
        for (mod in ModRegistry.findMods(HudMod::class.java)) {
            if (firstRender) mod.beginRender()
            // Preview must be selected before dimensions are queried, including empty HUDs.
            mod.showPreview = editingLayout
            if (mod.settings.getBoolean("enabled")) addHudModule(mod)
        }
        firstRender = false
        render()
    }

    private fun addHudModule(mod: HudMod) {
        // Configurable HUDs may have no visible content (for example, all keystrokes rows off).
        if (mod.width <= 0.0 || mod.height <= 0.0) return
        val settings = mod.settings
        val scale = settings.getDouble("scale")
        val scaleX = scale * (mod.realWidth / mod.width)
        val scaleY = scale * (mod.realHeight / mod.height)
        val position = settings.get("position", ScreenPosition::class.java)
        val moduleGroup =
            ElementGroup(
                "mod",
                position.getAbsoluteX(mod),
                position.getAbsoluteY(mod),
                scaleX,
                scaleY,
                Color.WHITE,
            )
        addChild(moduleGroup)
        mod.buildContent(moduleGroup)
    }

    companion object {
        private var firstRender = true
    }
}
