package com.github.conditioner.artemis.feature.borderless

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventHook
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds

/** Converts Minecraft fullscreen transitions to a borderless desktop window. */
open class BorderlessWindowMod(
    private val window: () -> GameWindow = { ArtemisClient.platform.window }
) : Mod(), ModDescriptor {
    private var lastFullscreen = false
    private var windowedBounds: WindowBounds? = null

    init {
        ArtemisClient.events.addListener(this)
    }

    @EventHook
    open fun onTick(event: TickEvent) {
        val window = window()
        val fullscreen = window.isFullscreen
        if (fullscreen != lastFullscreen) {
            if (fullscreen) {
                // Also handle enabling the mod while Minecraft is already fullscreen.
                if (windowedBounds == null) windowedBounds = window.bounds
                window.enterBorderless()
            } else {
                windowedBounds?.let(window::restoreWindow)
            }
            lastFullscreen = fullscreen
        } else if (!fullscreen) {
            windowedBounds = window.bounds
        }
    }

    override val displayName: String = "Windowed Fullscreen"
    override val id: String = "WindowedFullscreen"
    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")
}
