package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import net.minecraft.client.gui.GuiScreen

open class ClientGuiScreen : GuiScreen(), ClientScreenBridge {
	override fun keyTyped(character: Char, keyCode: Int) {
	}
}
