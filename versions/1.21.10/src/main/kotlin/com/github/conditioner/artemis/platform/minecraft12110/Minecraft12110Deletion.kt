package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.ui.control.HoldToConfirm
import net.minecraft.client.Minecraft
import net.minecraft.client.NarratorStatus
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.screens.ProgressScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import org.lwjgl.glfw.GLFW

internal object Minecraft12110Deletion {
	private const val WORLDS = "net/minecraft/client/gui/screens/worldselection"
	private const val SERVERS = "net/minecraft/client/gui/screens/multiplayer/JoinMultiplayerScreen"

	private val worldButton by lazy { field("$WORLDS/SelectWorldScreen", "deleteButton") }
	private val worlds by lazy { field("$WORLDS/SelectWorldScreen", "list") }
	private val worldSummary by lazy { field("$WORLDS/WorldSelectionList\$WorldListEntry", "summary") }
	private val serverButton by lazy { field(SERVERS, "deleteButton") }
	private val servers by lazy { field(SERVERS, "serverSelectionList") }
	private val deleteServer by lazy { method(SERVERS, "deleteCallback", "(Z)V", java.lang.Boolean.TYPE) }

	private val minecraft: Minecraft
		get() = Minecraft.getInstance()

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

	fun holdsToDelete(button: AbstractButton): Boolean {
		val expected =
			when (val screen = minecraft.screen) {
				is SelectWorldScreen -> worldButton.get(screen)
				is JoinMultiplayerScreen -> serverButton.get(screen)
				else -> return false
			}
		return expected === button && Minecraft12110Controls.styled() && minecraft.options.narrator().get() == NarratorStatus.OFF
	}

	fun dropsRepeat(key: Int, action: Int): Boolean {
		if (key != heldKey) return false
		if (action == GLFW.GLFW_RELEASE) heldKey = null
		return action == GLFW.GLFW_REPEAT
	}

	private fun selectedWorld(screen: SelectWorldScreen): WorldSelectionList.WorldListEntry? =
		(worlds.get(screen) as WorldSelectionList).selectedOpt.orElse(null)

	private fun selected(): Any? =
		when (val screen = minecraft.screen) {
			is SelectWorldScreen -> selectedWorld(screen)?.let(worldSummary::get)
			is JoinMultiplayerScreen ->
				((servers.get(screen) as ServerSelectionList).selected as? ServerSelectionList.OnlineServerEntry)?.serverData
			else -> null
		}

	private fun confirm() {
		when (val screen = minecraft.screen) {
			is SelectWorldScreen -> {
				val world = selectedWorld(screen) ?: return
				val list = worlds.get(screen) as WorldSelectionList
				minecraft.setScreen(ProgressScreen(true))
				world.doDeleteWorld()
				list.returnToScreen()
			}
			is JoinMultiplayerScreen -> deleteServer.invoke(screen, true)
		}
	}
}
