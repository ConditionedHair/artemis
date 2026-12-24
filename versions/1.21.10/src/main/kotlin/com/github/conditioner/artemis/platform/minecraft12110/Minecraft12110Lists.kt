package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.ControlStyle
import com.github.conditioner.artemis.ui.control.ListPainter
import com.github.conditioner.artemis.ui.control.MenuSprite
import com.github.conditioner.artemis.ui.control.RowLayout
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.platform.cursor.CursorTypes
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractScrollArea
import net.minecraft.client.gui.components.AbstractSelectionList
import net.minecraft.client.gui.components.ObjectSelectionList
import net.minecraft.client.gui.components.tabs.TabNavigationBar
import net.minecraft.client.gui.layouts.LayoutElement
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.Rect2i
import net.minecraft.resources.ResourceLocation

internal object Minecraft12110Lists {
	private const val POPUP = "net/minecraft/client/gui/components/CommandSuggestions\$SuggestionsList"
	private const val FOCUSED = -1
	private const val TOOLTIP_INSET = 8.0
	private const val POPUP_ROW = 12
	private const val SELECTED_TEXT = -256

	private val scrolling by lazy { field("net/minecraft/client/gui/components/AbstractScrollArea", "scrolling") }
	private val popupArea by lazy { field(POPUP, "rect") }
	private val popupOffset by lazy { field(POPUP, "offset") }
	private val popupCurrent by lazy { field(POPUP, "current") }
	private val popupChoices by lazy { field(POPUP, "suggestionList") }

	private class PlayButton(val list: AbstractSelectionList<*>, val entry: ObjectSelectionList.Entry<*>)

	private var drawn: PlayButton? = null
	private var popupDrawn = false

	fun drawScrollTrack(graphics: Any, bar: Area): Boolean = draw(graphics) { ListPainter.scrollTrack(it, bar) }

	fun drawScrollThumb(area: AbstractScrollArea, graphics: Any, bar: Area): Boolean =
		draw(graphics) { ListPainter.scrollThumb(it, bar, scrolling.getBoolean(area)) }

	fun drawArrow(graphics: Any, sprite: MenuSprite.Arrow, area: Area): Boolean =
		draw(graphics) { ListPainter.arrow(it, area.x, area.y, sprite.arrow, sprite.hovered) }

	fun drawPing(graphics: Any, sprite: MenuSprite.Ping, area: Area): Boolean =
		draw(graphics) { ListPainter.ping(it, area.x, area.y, sprite.lit, sprite.failed) }

	fun drawTooltip(graphics: Any, sprite: Area): Boolean =
		draw(graphics) {
			ListPainter.panel(
				it,
				Area(
					sprite.x + TOOLTIP_INSET, sprite.y + TOOLTIP_INSET,
					sprite.width - TOOLTIP_INSET * 2, sprite.height - TOOLTIP_INSET * 2,
				),
			)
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

	private fun playable(entry: ObjectSelectionList.Entry<*>): Boolean =
		Minecraft12110Controls.styled() &&
			(entry is ServerSelectionList.OnlineServerEntry || entry is ServerSelectionList.NetworkServerEntry)

	private fun row(entry: LayoutElement) = Area(entry.x, entry.y, entry.width, entry.height)

	private fun visible(list: AbstractSelectionList<*>) = Area(list.x, list.y, list.width, list.height)

	private fun draw(graphics: Any, paint: (GuiRenderer) -> Unit): Boolean {
		if (!Minecraft12110Controls.styled()) return false
		return ControlStyle.attempt {
			val platform = ArtemisClient.platform as Minecraft12110Platform
			platform.render(graphics as GuiGraphics) { paint(platform.renderer.menuRenderer) }
		}
	}
}
