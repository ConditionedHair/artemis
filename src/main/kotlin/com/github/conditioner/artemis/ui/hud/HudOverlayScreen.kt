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
            if (mod.settings.getBoolean("enabled")) addHudModule(mod, editingLayout)
        }
        firstRender = false
        render()
    }

    private fun addHudModule(mod: HudMod, editingLayout: Boolean) {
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
        mod.showPreview = editingLayout
        mod.buildContent(moduleGroup)
    }

    companion object {
        private var firstRender = true
    }
}
