package com.github.conditioner.artemis.platform

/** Native desktop window access. All operations belong to the game thread. */
interface GameWindow {
    /** Minecraft's requested fullscreen state, even when the native window is borderless. */
    val isFullscreen: Boolean
    val bounds: WindowBounds

    /** Uses the desktop display mode without changing Minecraft's requested fullscreen state. */
    fun enterBorderless()

    /** Restores a decorated, resizable window at the supplied bounds. */
    fun restoreWindow(bounds: WindowBounds)
}

data class WindowBounds(val x: Int, val y: Int, val width: Int, val height: Int)
