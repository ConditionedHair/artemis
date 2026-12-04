package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.game.GameAccess
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ScreenController

/** Keeps the HUD visible during gameplay and client-owned screens, not native menus. */
object HudVisibilityController {
    private var showing = false

    fun registerEvents() {
        EventManager.register(this, this::onTick)
    }

    @JvmStatic
    fun onTick(event: TickEvent) {
        val shouldShow = allowsHud(GameAccess.currentScreen)
        if (shouldShow && !showing) {
            ScreenController.show(HudOverlayScreen())
            showing = true
        } else if (!shouldShow && showing) {
            hideHud()
            showing = false
        }
    }

    @JvmStatic
    fun allowsHud(nativeScreen: Any?): Boolean =
        nativeScreen == null || nativeScreen is ClientScreenBridge

    private fun hideHud() {
        for (screen in ScreenController.activeScreens) {
            if (screen is HudOverlayScreen) ScreenController.close(screen)
        }
    }
}
