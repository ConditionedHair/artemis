package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.resource.ImageResources

/** White SVG artwork rasterised at 4x; order matches design/icons/rasterize.py. */
enum class UiIcon {
    MODULES_GRID,
    ARTEMIS_BOW,
    HUD_FRAME,
    ARMOR,
    CPS,
    FOV,
    FPS,
    GPS,
    ITEM_PHYSICS,
    KEYSTROKES,
    OLD_ANIMATIONS,
    OPTIMIZATIONS,
    PING,
    POTIONS,
    REACH,
    TOGGLE_SPRINT,
    MOUSE_DELAY_FIX,
    WINDOWED_FULLSCREEN,
    SETTINGS;

    fun draw(renderer: GuiRenderer, x: Double, y: Double, width: Double, height: Double) {
        renderer.drawImage(
            ImageResources.getResource(RESOURCE),
            x,
            y,
            width,
            height,
            ordinal * CELL_SIZE,
            0.0,
            CELL_SIZE,
            CELL_SIZE,
            entries.size * CELL_SIZE,
            CELL_SIZE,
        )
    }

    companion object {
        const val RESOURCE = "module-icons.png"
        const val CELL_SIZE = 96.0

        /** Stable registration IDs, not translated names. External modules get a generic glyph. */
        fun forModule(id: String): UiIcon =
            when (id) {
                "ArmorDisplay" -> ARMOR
                "CPSDisplay" -> CPS
                "FOVModifier" -> FOV
                "FPSDisplay" -> FPS
                "GPSDisplay" -> GPS
                "ItemPhysics" -> ITEM_PHYSICS
                "KeystrokesDisplay" -> KEYSTROKES
                "OldAnimations" -> OLD_ANIMATIONS
                "Optimizations" -> OPTIMIZATIONS
                "PingDisplay" -> PING
                "PotionDisplay" -> POTIONS
                "ReachDisplay" -> REACH
                "ToggleSprintSneak" -> TOGGLE_SPRINT
                "MouseDelayFix" -> MOUSE_DELAY_FIX
                "WindowedFullscreen" -> WINDOWED_FULLSCREEN
                else -> MODULES_GRID
            }
    }
}
