package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.ui.control.HoldToConfirm
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.ServerListEntryNormal
import net.minecraft.client.gui.ServerSelectionList
import net.minecraft.client.multiplayer.ServerData
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.Display

internal object Minecraft189Deletion {
	private const val SERVERS = "net/minecraft/client/gui/GuiMultiplayer"
	private const val LEFT_BUTTON = 0

	private val deleteButton by lazy { field(SERVERS, "btnDeleteServer") }
	private val servers by lazy { field(SERVERS, "serverListSelector") }
	private val confirming by lazy { field(SERVERS, "deletingServer") }

	private val screen: GuiMultiplayer?
		get() = Minecraft.getMinecraft().currentScreen as? GuiMultiplayer

	fun begin(button: Any): Boolean {
		val widget = button as GuiButton
		if (!Minecraft189Controls.styled() || !widget.enabled || !isDelete(widget)) return false
		HoldToConfirm.begin(
			widget, selected() ?: return false,
			held = { held(widget) },
			currentTarget = ::selected,
			confirm = ::confirm,
		)
		return true
	}

	fun isDelete(button: GuiButton): Boolean = screen?.let { deleteButton.get(it) === button } == true

	private fun held(button: GuiButton): Boolean =
		isDelete(button) && button.enabled && button.isMouseOver && Mouse.isButtonDown(LEFT_BUTTON) && Display.isActive()

	private fun list(): ServerSelectionList? = screen?.let { servers.get(it) as ServerSelectionList }

	private fun selected(): ServerData? {
		val list = list() ?: return null
		val index = list.func_148193_k().takeIf { it >= 0 } ?: return null
		return (list.getListEntry(index) as? ServerListEntryNormal)?.serverData
	}

	private fun confirm() {
		val open = screen ?: return
		val index = list()?.func_148193_k() ?: return
		confirming.setBoolean(open, true)
		open.confirmClicked(true, index)
	}
}
