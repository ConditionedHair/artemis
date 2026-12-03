package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import net.minecraft.client.gui.GuiScreen

/** Minecraft input host for the client's own screen stack. */
open class ClientGuiScreen : GuiScreen(), ClientScreenBridge {
    override fun keyTyped(character: Char, keyCode: Int) {
        // The client screen stack handles keyboard input, including Escape.
    }
}
