package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameWorlds
import com.github.conditioner.artemis.platform.InfoPart
import com.github.conditioner.artemis.platform.World
import com.github.conditioner.artemis.platform.WorldAction
import com.github.conditioner.artemis.platform.WorldList
import java.text.SimpleDateFormat
import java.util.Date
import net.minecraft.client.AnvilConverterException
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiCreateWorld
import net.minecraft.client.gui.GuiRenameWorld
import net.minecraft.client.resources.I18n
import net.minecraft.world.storage.SaveFormatComparator

internal object Minecraft189Worlds : GameWorlds {
	private val minecraft: Minecraft
		get() = Minecraft.getMinecraft()

	override val title: String
		get() = I18n.format("selectWorld.title")

	override val searchLabel = "Search"

	override val backLabel: String
		get() = I18n.format("gui.cancel")

	override var list: WorldList = WorldList.Loading
		private set

	override fun reload() {
		list =
			try {
				val dates = SimpleDateFormat()
				WorldList.Ready(minecraft.saveLoader.saveList.sorted().mapIndexed { index, save -> world(save, index, dates) })
			} catch (failure: AnvilConverterException) {
				WorldList.Failed(failure.message ?: "Unable to load worlds")
			}
	}

	private fun world(save: SaveFormatComparator, index: Int, dates: SimpleDateFormat) =
		World(
			id = save.fileName,
			name = save.displayName.orEmpty().ifEmpty { "${I18n.format("selectWorld.world")} ${index + 1}" },
			played = "${save.fileName} (${dates.format(Date(save.lastTimePlayed))})",
			info = info(save),
			picture = null,
			warning = emptyList(),
			playLabel = label(WorldAction.PLAY),
			quickPlay = true,
			actions = WorldAction.entries.toSet(),
		)

	private fun info(save: SaveFormatComparator): List<InfoPart> {
		if (save.requiresConversion()) return listOf(InfoPart(I18n.format("selectWorld.conversion")))
		val mode =
			if (save.isHardcoreModeEnabled) InfoPart(I18n.format("gameMode.hardcore"), emphasized = true)
			else InfoPart(I18n.format("gameMode.${save.enumGameType.getName()}"))
		return if (save.cheatsEnabled) listOf(mode, InfoPart(", ${I18n.format("selectWorld.cheats")}")) else listOf(mode)
	}

	override fun label(action: WorldAction): String =
		I18n.format(
			when (action) {
				WorldAction.PLAY -> "selectWorld.select"
				WorldAction.CREATE -> "selectWorld.create"
				WorldAction.EDIT -> "selectWorld.rename"
				WorldAction.DELETE -> "selectWorld.delete"
				WorldAction.RECREATE -> "selectWorld.recreate"
			},
		)

	override fun perform(action: WorldAction, world: World?) {
		val host = minecraft.currentScreen
		if (action == WorldAction.CREATE) return minecraft.displayGuiScreen(GuiCreateWorld(host))
		val id = checkNotNull(world).id
		val saves = minecraft.saveLoader
		when (action) {
			WorldAction.PLAY -> {
				minecraft.displayGuiScreen(null)
				if (saves.canLoadWorld(id)) minecraft.launchIntegratedServer(id, world.name, null)
			}
			WorldAction.EDIT -> minecraft.displayGuiScreen(GuiRenameWorld(host, id))
			WorldAction.DELETE -> {
				saves.flushCache()
				saves.deleteWorldDirectory(id)
				minecraft.displayGuiScreen(host)
			}
			else -> {
				val save = saves.getSaveLoader(id, false)
				val info = save.loadWorldInfo()
				save.flush()
				minecraft.displayGuiScreen(GuiCreateWorld(host).apply { recreateFromExistingWorld(info) })
			}
		}
	}

	override fun release() = Unit
}
