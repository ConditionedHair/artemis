package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds
import net.minecraft.client.Minecraft
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.DisplayMode

class Minecraft189Window : GameWindow {
    override val isFullscreen: Boolean
        get() = Minecraft.getMinecraft().isFullScreen

    override val bounds: WindowBounds
        get() =
            WindowBounds(Display.getX(), Display.getY(), Display.getWidth(), Display.getHeight())

    override fun enterBorderless() {
        System.setProperty("org.lwjgl.opengl.Window.undecorated", "true")
        Display.setDisplayMode(Display.getDesktopDisplayMode())
        Display.setLocation(0, 0)
        Display.setFullscreen(false)
        Display.setResizable(false)
    }

    override fun restoreWindow(bounds: WindowBounds) {
        System.clearProperty("org.lwjgl.opengl.Window.undecorated")
        Display.setLocation(bounds.x, bounds.y)
        Display.setDisplayMode(DisplayMode(bounds.width, bounds.height))
        Display.setResizable(true)
    }
}
