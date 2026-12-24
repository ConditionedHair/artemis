package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.HoldToConfirm
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.multiplayer.ServerData
import org.lwjgl.glfw.GLFW

internal object Minecraft12110Deletion {
	private const val SERVERS = "net/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen"

	private val deleteButton by lazy { field(SERVERS, "deleteButton") }
	private val servers by lazy { field(SERVERS, "serverSelectionList") }
	private val deleteServer by lazy { method(SERVERS, "deleteCallback", "(Z)V", java.lang.Boolean.TYPE) }

	private val minecraft: Minecraft
		get() = Minecraft.getInstance()

	private val screen: JoinMultiplayerScreen?
		get() = minecraft.screen as? JoinMultiplayerScreen

	private var heldKey: Int? = null

	fun begin(button: Any, input: Any): Boolean {
		val widget = button as AbstractButton
		if (!holdsToDelete(widget)) return false
		val target = selected() ?: return false
		val held: () -> Boolean =
			when (input) {
				is MouseButtonEvent -> { -> Minecraft12110Controls.isPressed(widget) }
				is KeyEvent -> {
					heldKey = input.key
					{ -> widget.isFocused && heldKey == input.key }
				}
				else -> return false
			}
		HoldToConfirm.begin(
			widget, target,
			held = { holdsToDelete(widget) && widget.active && minecraft.isWindowActive && held() },
			currentTarget = ::selected,
			confirm = ::confirm,
		)
		return true
	}

	fun holdsToDelete(button: AbstractButton): Boolean =
		screen?.let { deleteButton.get(it) === button } == true &&
			Minecraft12110Controls.styled() && !ArtemisClient.platform.narrating

	fun dropsRepeat(key: Int, action: Int): Boolean {
		if (key != heldKey) return false
		if (action == GLFW.GLFW_RELEASE) heldKey = null
		return action == GLFW.GLFW_REPEAT
	}

	private fun selected(): ServerData? {
		val list = servers.get(screen ?: return null) as ServerSelectionList
		return (list.selected as? ServerSelectionList.OnlineServerEntry)?.serverData
	}

	private fun confirm() {
		deleteServer.invoke(screen ?: return, true)
	}
}
