package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.shulkerpreview.PreviewLayout
import com.github.conditioner.artemis.mod.impl.shulkerpreview.PreviewLayout.Companion.BORDER
import com.github.conditioner.artemis.mod.impl.shulkerpreview.PreviewLayout.Companion.SLOT_SIZE
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.inventory.tooltip.TooltipComponent
import net.minecraft.world.item.ItemStack

internal class PreviewSlot(val stack: ItemStack, val label: String?)

internal class ShulkerPreviewTooltip(private val slots: List<PreviewSlot>, private val tint: Int) :
	TooltipComponent, ClientTooltipComponent {
	private val layout = PreviewLayout(slots.size)

	override fun getWidth(font: Font): Int = layout.width

	override fun getHeight(font: Font): Int = layout.height + SPACING

	override fun renderImage(font: Font, x: Int, y: Int, width: Int, height: Int, graphics: GuiGraphics) {
		graphics.drawWindow(x, y)
		slots.forEachIndexed { index, slot ->
			if (slot.stack.isEmpty) return@forEachIndexed
			val itemX = x + layout.itemX(index)
			val itemY = y + layout.itemY(index)
			graphics.renderItem(slot.stack, itemX, itemY)
			graphics.renderItemDecorations(font, slot.stack, itemX, itemY, slot.label)
		}
	}

	private fun GuiGraphics.drawWindow(x: Int, y: Int) {
		val slotsHeight = layout.rows * SLOT_SIZE
		drawStrip(x, y, 0, BORDER)
		drawStrip(x, y + BORDER, SLOTS_TOP, slotsHeight)
		drawStrip(x, y + BORDER + slotsHeight, WINDOW_HEIGHT - BORDER, BORDER)
	}

	private fun GuiGraphics.drawStrip(x: Int, y: Int, sourceY: Int, height: Int) {
		val left = layout.width - BORDER
		drawPart(x, y, 0, sourceY, left, height)
		drawPart(x + left, y, WINDOW_WIDTH - BORDER, sourceY, BORDER, height)
	}

	private fun GuiGraphics.drawPart(x: Int, y: Int, sourceX: Int, sourceY: Int, width: Int, height: Int) =
		blit(
			RenderPipelines.GUI_TEXTURED,
			WINDOW,
			x,
			y,
			sourceX.toFloat(),
			sourceY.toFloat(),
			width,
			height,
			TEXTURE_SIZE,
			TEXTURE_SIZE,
			tint,
		)

	private companion object {
		val WINDOW: ResourceLocation = ResourceLocation.withDefaultNamespace("textures/gui/container/shulker_box.png")
		const val TEXTURE_SIZE = 256
		const val WINDOW_WIDTH = 176
		const val WINDOW_HEIGHT = 166
		const val SLOTS_TOP = 17
		const val SPACING = 4
	}
}
