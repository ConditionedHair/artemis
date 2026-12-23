package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.ControlStyle
import com.github.conditioner.artemis.ui.control.ListPainter
import com.github.conditioner.artemis.ui.control.RowArrow
import com.github.conditioner.artemis.ui.control.RowLayout
import com.github.conditioner.artemis.ui.render.GuiRenderer
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.PositionedSoundRecord
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.GuiClickableScrolledSelectionListProxy
import net.minecraft.client.gui.GuiMultiplayer
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import net.minecraft.client.gui.GuiSimpleScrolledSelectionListProxy
import net.minecraft.client.gui.GuiSlot
import net.minecraft.client.gui.GuiSlotRealmsProxy
import net.minecraft.client.gui.ServerListEntryLanScan
import net.minecraft.client.gui.ServerSelectionList
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.util.ResourceLocation
import org.lwjgl.input.Mouse

internal object Minecraft189Lists {
	private const val GUI_SLOT = "net/minecraft/client/gui/GuiSlot"
	private const val BAR_WIDTH = 6
	private const val SMALLEST_THUMB = 32
	private const val THUMB_MARGIN = 8
	private const val ROW_MARGIN = 2
	private const val TEXT_MARGIN = 4
	private const val PING_WIDTH = 10
	private const val PING_TOP = 176
	private const val PING_ICON_HEIGHT = 8
	private const val PING_LEVELS = 5
	private const val PACK_PICTURE = 32f
	private const val HIGHLIGHTED = 32f
	private const val TOOLTIP_OFFSET = 12
	private const val TOOLTIP_FLIP = 28
	private const val TOOLTIP_PADDING = 4
	private const val LINE_HEIGHT = 10
	private const val TITLE_GAP = 2

	private val top by lazy { field(GUI_SLOT, "top") }
	private val bottom by lazy { field(GUI_SLOT, "bottom") }
	private val left by lazy { field(GUI_SLOT, "left") }
	private val right by lazy { field(GUI_SLOT, "right") }
	private val width by lazy { field(GUI_SLOT, "width") }
	private val clickY by lazy { field(GUI_SLOT, "initialClickY") }
	private val scrollDirection by lazy { field(GUI_SLOT, "scrollMultiplier") }
	private val scrolled by lazy { field(GUI_SLOT, "amountScrolled") }
	private val contentHeight by lazy { method(GUI_SLOT, "getContentHeight", "()I") }
	private val scrollBarX by lazy { method(GUI_SLOT, "getScrollBarX", "()I") }
	private val worldList by lazy { field("net/minecraft/client/gui/GuiSelectWorld", "availableWorlds") }
	private val selectedWorld by lazy { field("net/minecraft/client/gui/GuiSelectWorld", "selectedIndex") }
	private val serverList by lazy { field("net/minecraft/client/gui/GuiMultiplayer", "serverListSelector") }

	private class PlayButton(val list: GuiSlot, val slot: Int, val row: Area, val visible: Area)

	private var drawing: PlayButton? = null
	private var drawn: PlayButton? = null

	private val minecraft: Minecraft
		get() = Minecraft.getMinecraft()

	fun drawScrollbar(range: Int, list: Any): Int {
		drawn = drawing
		drawing = null
		if (range <= 0 || !styles(list)) return range
		val slots = list as GuiSlot
		val done =
			draw { renderer ->
				val listTop = top.getInt(slots)
				val height = bottom.getInt(slots) - listTop
				val content = contentHeight.invoke(slots) as Int
				val thumb = (height * height / content).coerceAtMost(height - THUMB_MARGIN).coerceAtLeast(SMALLEST_THUMB)
				val travelled = scrolled.getFloat(slots).toInt() * (height - thumb) / range
				val x = scrollBarX.invoke(slots) as Int
				val dragging =
					Mouse.isButtonDown(0) && scrollDirection.getFloat(slots) < 0f && clickY.getInt(slots) >= 0
				ListPainter.scrollTrack(renderer, Area(x, listTop, BAR_WIDTH, height))
				ListPainter.scrollThumb(
					renderer, Area(x, listTop + travelled.coerceAtLeast(0), BAR_WIDTH, thumb), dragging,
				)
			}
		return if (done) 0 else range
	}

	fun drawSelection(list: Any, slotY: Int): Boolean {
		if (!styles(list)) return false
		val slots = list as GuiSlot
		return draw { renderer ->
			val row = row(slots, slotY)
			if (overlaps(row, visible(slots))) ListPainter.selection(renderer, row, focused = false)
		}
	}

	fun drawPlay(list: Any, slot: Int, slotY: Int, mouseX: Int, mouseY: Int) {
		if (!playable(list, slot)) return
		val slots = list as GuiSlot
		draw { renderer ->
			val row = row(slots, slotY)
			val visible = visible(slots)
			if (overlaps(row, visible)) {
				ListPainter.play(renderer, row, RowLayout.playClicked(row, visible, mouseX.toDouble(), mouseY.toDouble()))
				drawing = PlayButton(slots, slot, row, visible)
			}
		}
	}

	fun rowWidth(width: Int, list: Any, slot: Int): Int =
		if (playable(list, slot)) width - RowLayout.RESERVED else width

	fun drawRowText(screen: Any, font: Any, text: Any, x: Int, y: Int, color: Int, list: Any, slot: Int) {
		val renderer = font as FontRenderer
		val full = text as String
		val shown =
			if (playable(list, slot)) {
				renderer.shortened(full, (list as GuiSlot).listWidth - RowLayout.RESERVED - TEXT_MARGIN)
			} else {
				full
			}
		(screen as Gui).drawString(renderer, shown, x, y, color)
	}

	private fun FontRenderer.shortened(text: String, space: Int): String =
		if (getStringWidth(text) <= space) text
		else trimStringToWidth(text, space - getStringWidth("...")) + "..."

	fun playClicked(screen: Any): Boolean {
		if (!Mouse.getEventButtonState() || Mouse.getEventButton() != 0) return false
		val button = drawn ?: return false
		val gui = screen as GuiScreen
		if (!playable(button.list, button.slot)) return false
		val x = Mouse.getEventX() * gui.width / minecraft.displayWidth
		val y = gui.height - Mouse.getEventY() * gui.height / minecraft.displayHeight - 1
		if (!RowLayout.playClicked(button.row, button.visible, x.toDouble(), y.toDouble())) return false
		drawn = null
		minecraft.soundHandler.playSound(PositionedSoundRecord.create(ResourceLocation("gui.button.press"), 1f))
		when (gui) {
			is GuiSelectWorld -> gui.func_146615_e(button.slot)
			is GuiMultiplayer -> gui.connectToSelected()
		}
		return true
	}

	fun drawServerSprite(
		x: Int,
		y: Int,
		u: Float,
		v: Float,
		width: Int,
		height: Int,
		textureWidth: Float,
		textureHeight: Float,
	) {
		val done =
			if (width == PING_WIDTH) {
				val level = (v.toInt() - PING_TOP) / PING_ICON_HEIGHT
				val searching = u > 0f
				drawSprite(y, height) {
					ListPainter.ping(
						it, x.toDouble(), y.toDouble(), if (searching) level + 1 else PING_LEVELS - level,
						failed = !searching && level >= PING_LEVELS,
					)
				}
			} else {
				val arrow =
					when (u) {
						0f -> RowArrow.JOIN_SERVER
						96f -> RowArrow.SERVER_UP
						64f -> RowArrow.SERVER_DOWN
						else -> null
					}
				drawArrow(arrow, x, y, v, height)
			}
		if (!done) Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, width, height, textureWidth, textureHeight)
	}

	fun drawPackSprite(
		x: Int,
		y: Int,
		u: Float,
		v: Float,
		width: Int,
		height: Int,
		textureWidth: Float,
		textureHeight: Float,
	) {
		val arrow =
			when {
				textureWidth == PACK_PICTURE -> null
				u == 0f -> RowArrow.PACK_ON
				u == 32f -> RowArrow.PACK_OFF
				u == 96f -> RowArrow.PACK_UP
				u == 64f -> RowArrow.PACK_DOWN
				else -> null
			}
		if (drawArrow(arrow, x, y, v, height)) return
		Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, width, height, textureWidth, textureHeight)
	}

	private fun drawArrow(arrow: RowArrow?, x: Int, y: Int, v: Float, height: Int): Boolean =
		arrow != null && drawSprite(y, height) {
			ListPainter.arrow(it, x.toDouble(), y.toDouble(), arrow, hovered = v == HIGHLIGHTED)
		}

	private fun drawSprite(y: Int, height: Int, paint: (GuiRenderer) -> Unit): Boolean {
		val screen = minecraft.currentScreen ?: return false
		if (y + height < 0 || y > screen.height || !Minecraft189Controls.styled()) return false
		return draw(paint)
	}

	fun drawTooltip(screen: Any, lines: Any, mouseX: Int, mouseY: Int): Boolean {
		val text = lines as List<*>
		if (text.isEmpty() || !Minecraft189Controls.styled()) return false
		val gui = screen as GuiScreen
		val font = minecraft.fontRendererObj
		val width = text.maxOf { font.getStringWidth(it as String) }
		val height = text.size * LINE_HEIGHT - TITLE_GAP + if (text.size > 1) TITLE_GAP else 0
		var x = mouseX + TOOLTIP_OFFSET
		if (x + width > gui.width) x -= TOOLTIP_FLIP + width
		var y = mouseY - TOOLTIP_OFFSET
		if (y + height + 6 > gui.height) y = gui.height - height - 6
		GlStateManager.disableRescaleNormal()
		RenderHelper.disableStandardItemLighting()
		GlStateManager.disableLighting()
		GlStateManager.disableDepth()
		val done =
			draw {
				ListPainter.panel(
					it,
					Area(
						x - TOOLTIP_PADDING, y - TOOLTIP_PADDING, width + TOOLTIP_PADDING * 2, height + TOOLTIP_PADDING * 2,
					),
				)
			}
		if (!done) return false
		text.forEachIndexed { index, line ->
			val lineY = y + index * LINE_HEIGHT + if (index > 0) TITLE_GAP else 0
			font.drawStringWithShadow(line as String, x.toFloat(), lineY.toFloat(), -1)
		}
		GlStateManager.enableLighting()
		GlStateManager.enableDepth()
		RenderHelper.enableStandardItemLighting()
		GlStateManager.enableRescaleNormal()
		return true
	}

	private fun styles(list: Any): Boolean =
		Minecraft189Controls.styled() && list !is GuiSlotRealmsProxy &&
			list !is GuiClickableScrolledSelectionListProxy && list !is GuiSimpleScrolledSelectionListProxy

	private fun playable(list: Any, slot: Int): Boolean {
		if (!Minecraft189Controls.styled()) return false
		return when (val screen = minecraft.currentScreen) {
			is GuiSelectWorld -> worldList.get(screen) === list && selectedWorld.getInt(screen) == slot
			is GuiMultiplayer ->
				serverList.get(screen) === list && (list as ServerSelectionList).func_148193_k() == slot &&
					list.getListEntry(slot) !is ServerListEntryLanScan
			else -> false
		}
	}

	private fun row(list: GuiSlot, slotY: Int): Area {
		val half = list.listWidth / 2
		return Area(left.getInt(list) + width.getInt(list) / 2 - half, slotY - ROW_MARGIN, half * 2, list.slotHeight)
	}

	private fun visible(list: GuiSlot): Area {
		val x = left.getInt(list)
		val y = top.getInt(list)
		return Area(x, y, right.getInt(list) - x, bottom.getInt(list) - y)
	}

	private fun overlaps(row: Area, visible: Area): Boolean =
		row.y < visible.y + visible.height && row.y + row.height > visible.y

	private fun draw(paint: (GuiRenderer) -> Unit): Boolean =
		ControlStyle.attempt {
			Minecraft189RenderState.shared { paint(ArtemisClient.platform.renderer.menuRenderer) }
		}
}
