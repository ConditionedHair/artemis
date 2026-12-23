package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.ControlStyle
import com.github.conditioner.artemis.ui.control.ListPainter
import com.github.conditioner.artemis.ui.control.RowArrow
import com.github.conditioner.artemis.ui.control.RowLayout
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.platform.cursor.CursorTypes
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractSelectionList
import net.minecraft.client.gui.components.ObjectSelectionList
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.components.tabs.TabNavigationBar
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.Rect2i
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.storage.LevelSummary

internal object Minecraft12110Lists {
	private const val WORLDS = "net/minecraft/client/gui/screens/worldselection/WorldSelectionList"
	private const val WORLD_ENTRY = "$WORLDS\$WorldListEntry"
	private const val POPUP = "net/minecraft/client/gui/components/CommandSuggestions\$SuggestionsList"
	private const val FOCUSED = -1
	private const val WORLD_TEXT_LEFT = 35
	private const val HIGHLIGHTED = "_highlighted"
	private const val PING = "server_list/ping_"
	private const val PINGING = "server_list/pinging_"
	private const val TOOLTIP_PADDING = 4
	private const val POPUP_ROW = 12
	private const val SELECTED_TEXT = -256

	private val scrolling by lazy { field("net/minecraft/client/gui/components/AbstractScrollArea", "scrolling") }
	private val worldSummary by lazy { field(WORLD_ENTRY, "summary") }
	private val worldList by lazy { field(WORLD_ENTRY, "list") }
	private val worldTexts by lazy {
		listOf("worldNameText", "idAndLastPlayedText", "infoText").map { field(WORLD_ENTRY, it) }
	}
	private val entryType by lazy { field(WORLDS, "entryType") }
	private val popupArea by lazy { field(POPUP, "rect") }
	private val popupOffset by lazy { field(POPUP, "offset") }
	private val popupCurrent by lazy { field(POPUP, "current") }
	private val popupChoices by lazy { field(POPUP, "suggestionList") }

	private class PlayButton(val list: AbstractSelectionList<*>, val entry: ObjectSelectionList.Entry<*>)

	private var drawn: PlayButton? = null
	private var popupDrawn = false

	fun drawScrollSprite(
		graphics: Any,
		pipeline: Any,
		sprite: Any,
		x: Int,
		y: Int,
		width: Int,
		height: Int,
		area: Any,
	) {
		val bar = Area(x, y, width, height)
		val done =
			when ((sprite as ResourceLocation).path) {
				"widget/scroller_background" -> draw(graphics) { ListPainter.scrollTrack(it, bar) }
				"widget/scroller" -> draw(graphics) { ListPainter.scrollThumb(it, bar, scrolling.getBoolean(area)) }
				else -> false
			}
		if (!done) blit(graphics, pipeline, sprite, x, y, width, height)
	}

	fun drawSelection(graphics: Any, entry: Any, color: Int): Boolean =
		draw(graphics) {
			ListPainter.selection(it, row(entry as LayoutElement), focused = color == FOCUSED)
		}

	fun drawPlay(list: Any, graphics: Any, mouseX: Int, mouseY: Int, entry: Any) {
		val rows = list as AbstractSelectionList<*>
		val row = entry as? ObjectSelectionList.Entry<*> ?: return
		if (rows.selected !== row || !playable(row)) return
		val hovered = RowLayout.playClicked(row(row), visible(rows), mouseX.toDouble(), mouseY.toDouble())
		if (!draw(graphics) { ListPainter.play(it, row(row), hovered) }) return
		drawn = PlayButton(rows, row)
		if (hovered) (graphics as GuiGraphics).requestCursor(CursorTypes.POINTING_HAND)
	}

	fun playClicked(entry: Any, event: Any): Boolean {
		val button = drawn ?: return false
		val click = event as MouseButtonEvent
		if (button.entry !== entry || click.button() != 0 || !hasPlay(button.entry)) return false
		return RowLayout.playClicked(row(button.entry), visible(button.list), click.x(), click.y())
	}

	fun beforePlay(edge: Int, entry: Any): Int =
		if (hasPlay(entry as ObjectSelectionList.Entry<*>)) edge - RowLayout.RESERVED else edge

	fun fitWorldText(entry: Any) {
		val row = entry as WorldSelectionList.WorldListEntry
		val width = beforePlay(row.contentWidth, row) - WORLD_TEXT_LEFT
		worldTexts.forEach { (it.get(row) as StringWidget).setMaxWidth(width) }
	}

	fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int) {
		val path = (sprite as ResourceLocation).path
		val left = x.toDouble()
		val top = y.toDouble()
		val arrow = arrow(path.removeSuffix(HIGHLIGHTED))
		val done =
			when {
				arrow != null ->
					draw(graphics) { ListPainter.arrow(it, left, top, arrow, hovered = path.endsWith(HIGHLIGHTED)) }
				path == "server_list/unreachable" || path == "server_list/incompatible" ->
					draw(graphics) { ListPainter.ping(it, left, top, 0, failed = true) }
				path.startsWith(PING) || path.startsWith(PINGING) ->
					draw(graphics) { ListPainter.ping(it, left, top, path.substringAfterLast('_').toInt(), failed = false) }
				else -> false
			}
		if (!done) blit(graphics, pipeline, sprite, x, y, width, height)
	}

	private fun arrow(path: String): RowArrow? =
		when (path) {
			"world_list/join" -> RowArrow.JOIN_WORLD
			"server_list/join" -> RowArrow.JOIN_SERVER
			"server_list/move_up" -> RowArrow.SERVER_UP
			"server_list/move_down" -> RowArrow.SERVER_DOWN
			"transferable_list/select" -> RowArrow.PACK_ON
			"transferable_list/unselect" -> RowArrow.PACK_OFF
			"transferable_list/move_up" -> RowArrow.PACK_UP
			"transferable_list/move_down" -> RowArrow.PACK_DOWN
			else -> null
		}

	fun drawTabBar(bar: Any, graphics: Any) {
		val shape = (bar as TabNavigationBar).rectangle
		draw(graphics) { ListPainter.tabBar(it, Area(0, shape.top(), (graphics as GuiGraphics).guiWidth(), shape.height())) }
	}

	fun drawTabLine(
		graphics: Any,
		pipeline: Any,
		texture: Any,
		x: Int,
		y: Int,
		u: Float,
		v: Float,
		width: Int,
		height: Int,
		textureWidth: Int,
		textureHeight: Int,
	) {
		if (draw(graphics) { ListPainter.tabLine(it, x.toDouble(), (y + height).toDouble(), width.toDouble()) }) return
		(graphics as GuiGraphics).blit(
			pipeline as RenderPipeline, texture as ResourceLocation, x, y, u, v, width, height, textureWidth, textureHeight,
		)
	}

	fun drawTooltip(graphics: Any, x: Int, y: Int, width: Int, height: Int): Boolean =
		draw(graphics) {
			ListPainter.panel(
				it,
				Area(
					x - TOOLTIP_PADDING, y - TOOLTIP_PADDING, width + TOOLTIP_PADDING * 2, height + TOOLTIP_PADDING * 2,
				),
			)
		}

	fun drawPopup(popup: Any, graphics: Any) {
		popupDrawn =
			draw(graphics) {
				val rows = popupArea.get(popup) as Rect2i
				val offset = popupOffset.getInt(popup)
				val shown = rows.height / POPUP_ROW
				val choices = (popupChoices.get(popup) as List<*>).size
				ListPainter.panel(it, Area(rows.x - 1, rows.y - 1, rows.width + 2, rows.height + 2))
				val selected = popupCurrent.getInt(popup) - offset
				if (selected in 0 until shown) {
					ListPainter.completionRow(it, Area(rows.x, rows.y + selected * POPUP_ROW, rows.width, POPUP_ROW))
				}
				if (offset > 0) ListPainter.moreLine(it, Area(rows.x, rows.y - 1, rows.width, 1))
				if (choices > offset + shown) ListPainter.moreLine(it, Area(rows.x, rows.y + rows.height, rows.width, 1))
			}
	}

	fun fillPopup(graphics: Any, left: Int, top: Int, right: Int, bottom: Int, color: Int) {
		if (!popupDrawn) (graphics as GuiGraphics).fill(left, top, right, bottom, color)
	}

	fun drawPopupText(graphics: Any, font: Any, text: Any, x: Int, y: Int, color: Int) {
		val shown = if (popupDrawn) ListPainter.completionText(selected = color == SELECTED_TEXT).rgb else color
		(graphics as GuiGraphics).drawString(font as Font, text as String, x, y, shown)
	}

	fun fillUsage(graphics: Any, left: Int, top: Int, right: Int, bottom: Int, color: Int) {
		if (draw(graphics) { ListPainter.usageLine(it, Area(left, top, right - left, bottom - top)) }) return
		(graphics as GuiGraphics).fill(left, top, right, bottom, color)
	}

	private fun hasPlay(entry: ObjectSelectionList.Entry<*>): Boolean {
		val button = drawn ?: return false
		return button.entry === entry && button.list.selected === entry && playable(entry)
	}

	private fun playable(entry: ObjectSelectionList.Entry<*>): Boolean {
		if (!Minecraft12110Controls.styled()) return false
		if (entry is ServerSelectionList.OnlineServerEntry || entry is ServerSelectionList.NetworkServerEntry) return true
		if (entry !is WorldSelectionList.WorldListEntry) return false
		val summary = worldSummary.get(entry) as LevelSummary
		return entryType.get(worldList.get(entry)) == WorldSelectionList.EntryType.SINGLEPLAYER &&
			summary.primaryActionActive() && summary.primaryActionMessage() === LevelSummary.PLAY_WORLD
	}

	private fun row(entry: LayoutElement) = Area(entry.x, entry.y, entry.width, entry.height)

	private fun visible(list: AbstractSelectionList<*>) = Area(list.x, list.y, list.width, list.height)

	private fun blit(graphics: Any, pipeline: Any, sprite: ResourceLocation, x: Int, y: Int, width: Int, height: Int) =
		(graphics as GuiGraphics).blitSprite(pipeline as RenderPipeline, sprite, x, y, width, height)

	private fun draw(graphics: Any, paint: (GuiRenderer) -> Unit): Boolean {
		if (!Minecraft12110Controls.styled()) return false
		return ControlStyle.attempt {
			val platform = ArtemisClient.platform as Minecraft12110Platform
			platform.render(graphics as GuiGraphics) { paint(platform.renderer.menuRenderer) }
		}
	}
}
