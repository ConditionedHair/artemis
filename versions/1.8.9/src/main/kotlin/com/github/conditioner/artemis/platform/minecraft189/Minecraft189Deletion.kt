package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.ui.control.HoldToConfirm
import java.lang.reflect.Field
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import net.minecraft.client.gui.ServerListEntryNormal
import net.minecraft.client.gui.ServerSelectionList
import org.lwjgl.input.Mouse
import org.lwjgl.opengl.Display

internal object Minecraft189Deletion {
	private const val WORLDS = "net/minecraft/client/gui/GuiSelectWorld"
	private const val SERVERS = "net/minecraft/client/gui/GuiMultiplayer"
	private const val LEFT_BUTTON = 0

	private val worldButton by lazy { field(WORLDS, "deleteButton") }
	private val worldIndex by lazy { field(WORLDS, "selectedIndex") }
	private val worldFolder by lazy { method(WORLDS, "func_146621_a", "(I)Ljava/lang/String;", Integer.TYPE) }
	private val confirmingWorld by lazy { field(WORLDS, "confirmingDelete") }
	private val serverButton by lazy { field(SERVERS, "btnDeleteServer") }
	private val servers by lazy { field(SERVERS, "serverListSelector") }
	private val confirmingServer by lazy { field(SERVERS, "deletingServer") }

	private class Selected(val index: Int, val item: Any)

	private val screen: GuiScreen?
		get() = Minecraft.getMinecraft().currentScreen

	fun begin(screen: Any, button: Any): Boolean {
		val widget = button as GuiButton
		if (!Minecraft189Controls.styled() || !widget.enabled || !isDelete(widget)) return false
		val target = selected(screen)?.item ?: return false
		HoldToConfirm.begin(
			widget, target,
			held = { held(widget) },
			currentTarget = { this.screen?.let { selected(it)?.item } },
			confirm = { confirm(screen) },
		)
		return true
	}

	fun isDelete(button: GuiButton): Boolean =
		when (val open = screen) {
			is GuiSelectWorld -> worldButton.get(open) === button
			is GuiMultiplayer -> serverButton.get(open) === button
			else -> false
		}

	private fun held(button: GuiButton): Boolean =
		isDelete(button) && button.enabled && button.isMouseOver && Mouse.isButtonDown(LEFT_BUTTON) && Display.isActive()

	private fun selected(screen: Any): Selected? =
		when (screen) {
			is GuiSelectWorld ->
				worldIndex.getInt(screen).takeIf { it >= 0 }?.let { Selected(it, worldFolder.invoke(screen, it)) }
			is GuiMultiplayer -> {
				val list = servers.get(screen) as ServerSelectionList
				val index = list.func_148193_k()
				val entry = if (index < 0) null else list.getListEntry(index) as? ServerListEntryNormal
				entry?.let { Selected(index, it.serverData) }
			}
			else -> null
		}

	private fun confirm(screen: Any) {
		val index = selected(screen)?.index ?: return
		when (screen) {
			is GuiSelectWorld -> screen.confirm(confirmingWorld) { confirmClicked(true, index) }
			is GuiMultiplayer -> screen.confirm(confirmingServer) { confirmClicked(true, index) }
		}
	}

	private inline fun <T : GuiScreen> T.confirm(asked: Field, answer: T.() -> Unit) {
		asked.setBoolean(this, true)
		answer()
	}
}
