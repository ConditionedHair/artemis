package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.GameWorlds
import com.github.conditioner.artemis.platform.InfoPart
import com.github.conditioner.artemis.platform.World
import com.github.conditioner.artemis.platform.WorldAction
import com.github.conditioner.artemis.platform.WorldList
import java.time.Instant
import java.util.Optional
import java.util.concurrent.CompletableFuture
import net.minecraft.ChatFormatting
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.FaviconTexture
import net.minecraft.client.gui.screens.GenericMessageScreen
import net.minecraft.client.gui.screens.ProgressScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList.WorldListEntry
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.world.level.storage.LevelStorageException
import net.minecraft.world.level.storage.LevelSummary

internal object Minecraft12110Worlds : GameWorlds {
	private const val ENTRY = "net/minecraft/client/gui/screens/worldselection/WorldSelectionList\$WorldListEntry"
	private const val WARNING_WIDTH = 175

	private val icon by lazy { field(ENTRY, "icon") }
	private val experimental = TextColor.fromLegacyFormat(ChatFormatting.YELLOW)

	private val minecraft: Minecraft
		get() = Minecraft.getInstance()

	private var pending: CompletableFuture<List<LevelSummary>>? = null
	private var shown: WorldList = WorldList.Loading
	private var native: WorldSelectionList? = null
	private var entries = emptyMap<String, WorldListEntry>()

	override val title: String
		get() = I18n.get("selectWorld.title")

	override val searchLabel: String
		get() = I18n.get("selectWorld.search")

	override val backLabel: String
		get() = I18n.get("gui.back")

	override val list: WorldList
		get() {
			val loaded = pending?.takeIf { it.isDone } ?: return shown
			pending = null
			shown = if (loaded.isCompletedExceptionally) failed(loaded.exceptionNow()) else WorldList.Ready(show(loaded.join()))
			return shown
		}

	override fun reload() {
		release()
		try {
			pending = minecraft.levelSource.run { loadLevelSummaries(findLevelCandidates()) }
		} catch (failure: LevelStorageException) {
			shown = WorldList.Failed(failure.messageComponent.string)
		}
	}

	private fun failed(failure: Throwable) = WorldList.Failed(failure.message ?: I18n.get("selectWorld.unable_to_load"))

	private fun show(summaries: List<LevelSummary>): List<World> {
		if (summaries.isEmpty()) return emptyList()
		val rows = nativeList(checkNotNull(minecraft.screen))
		entries = summaries.associate { it.levelId to WorldListEntry(rows, it) }
		return summaries.map { world(it, entries.getValue(it.levelId)) }
	}

	private fun nativeList(host: Screen): WorldSelectionList =
		native?.takeIf { it.screen === host }
			?: WorldSelectionList.Builder(minecraft, host).build().also {
				it.children().forEach(WorldSelectionList.Entry::close)
				native = it
			}

	private fun world(summary: LevelSummary, entry: WorldListEntry): World {
		val played = summary.lastPlayed
		val date = if (played == -1L) "" else " (${WorldSelectionList.DATE_FORMAT.format(Instant.ofEpochMilli(played))})"
		val playable = summary.primaryActionActive()
		return World(
			id = summary.levelId,
			name = summary.levelName,
			played = summary.levelId + date,
			info = info(summary.info),
			picture = (icon.get(entry) as FaviconTexture).textureLocation(),
			warning = warning(summary),
			playLabel = summary.primaryActionMessage().string,
			quickPlay = playable && summary.primaryActionMessage() === LevelSummary.PLAY_WORLD,
			actions =
				buildSet {
					if (playable) add(WorldAction.PLAY)
					if (summary.canEdit()) add(WorldAction.EDIT)
					if (summary.canDelete()) add(WorldAction.DELETE)
					if (summary.canRecreate()) add(WorldAction.RECREATE)
				},
		)
	}

	private fun info(text: Component): List<InfoPart> =
		buildList {
			val add =
				FormattedText.StyledContentConsumer<Unit> { style, part ->
					add(InfoPart(part, emphasized = style.color.let { it != null && it != experimental }))
					Optional.empty()
				}
			text.visit(add, Style.EMPTY)
		}

	private fun warning(summary: LevelSummary): List<String> {
		val keys =
			when {
				summary is LevelSummary.SymlinkLevelSummary || summary is LevelSummary.CorruptedLevelSummary -> emptyList()
				summary.isLocked -> listOf("locked")
				summary.requiresManualConversion() -> listOf("conversion.tooltip")
				!summary.isCompatible -> listOf("incompatible.tooltip")
				summary.isDowngrade -> listOf("tooltip.fromNewerVersion1", "tooltip.fromNewerVersion2")
				summary.shouldBackup() && !SharedConstants.getCurrentVersion().stable() ->
					listOf("tooltip.snapshot1", "tooltip.snapshot2")
				else -> emptyList()
			}
		return keys.flatMap { key ->
			minecraft.font.splitter.splitLines(I18n.get("selectWorld.$key"), WARNING_WIDTH, Style.EMPTY).map(FormattedText::getString)
		}
	}

	override fun label(action: WorldAction): String =
		if (action == WorldAction.PLAY) LevelSummary.PLAY_WORLD.string else I18n.get("selectWorld.${action.name.lowercase()}")

	override fun perform(action: WorldAction, world: World?) {
		val host = checkNotNull(minecraft.screen)
		if (action == WorldAction.CREATE) return CreateWorldScreen.openFresh(minecraft) { minecraft.setScreen(host) }
		val entry = entries.getValue(checkNotNull(world).id)
		var finished = false
		try {
			perform(action, entry, host)
			finished = true
		} finally {
			if (minecraft.screen is GenericMessageScreen && (!finished || action == WorldAction.EDIT)) minecraft.setScreen(host)
		}
	}

	private fun perform(action: WorldAction, entry: WorldListEntry, host: Screen) {
		when (action) {
			WorldAction.PLAY -> entry.joinWorld()
			WorldAction.DELETE -> {
				minecraft.setScreen(ProgressScreen(true))
				try {
					entry.doDeleteWorld()
				} finally {
					minecraft.setScreen(host)
				}
			}
			WorldAction.EDIT -> entry.editWorld()
			else -> entry.recreateWorld()
		}
	}

	override fun release() {
		pending = null
		shown = WorldList.Loading
		entries.values.forEach(WorldListEntry::close)
		entries = emptyMap()
	}
}
