package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.inventory.EnderChestTracker
import com.github.conditioner.artemis.mod.impl.shulkerpreview.PreviewLayout
import com.github.conditioner.artemis.mod.impl.shulkerpreview.PreviewMode
import com.github.conditioner.artemis.mod.impl.shulkerpreview.ShulkerPreviewMod
import com.github.conditioner.artemis.mod.impl.shulkerpreview.StackMerger
import java.util.function.Consumer
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.core.NonNullList
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.util.ARGB
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.ShulkerBoxBlock

internal object Minecraft12110ShulkerPreview {
	private const val WHITE = 0xFFFFFFFF.toInt()
	private const val UNDYED = 0xFF976797.toInt()
	private const val ENDER = 0xFF1F5F54.toInt()
	private const val LIGHTENING = 0.3f

	fun preview(box: ItemStack): ShulkerPreviewTooltip? {
		val mod = activeMod() ?: return null
		val mode = mod.mode
		if (mode == PreviewMode.HIDDEN) return null
		val contents = contents(mod, box) ?: return null
		val tint = if (mod.matchesBoxColor) ARGB.lerp(LIGHTENING, color(box), WHITE) else WHITE
		val slots = if (mode == PreviewMode.FULL) contents.map(::labelled) else totals(mod, contents)
		return ShulkerPreviewTooltip(slots, tint)
	}

	fun describe(box: ItemStack, lines: Consumer<Component>): Boolean {
		val mod = activeMod() ?: return false
		val contents = contents(mod, box) ?: return false
		if (mod.hidesItemList) {
			val used = contents.count { !it.isEmpty }
			lines.accept(
				Component.literal("$used of ${contents.size} slots used").withStyle(ChatFormatting.GRAY),
			)
		}
		mod.hint?.let { hint ->
			lines.accept(
				Component.literal("${hint.keys}: ").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(hint.action).withStyle(ChatFormatting.WHITE)),
			)
		}
		return mod.hidesItemList
	}

	private fun activeMod(): ShulkerPreviewMod? =
		ShulkerPreviewMod.active?.takeIf { Minecraft.getInstance().isSameThread }

	private fun contents(mod: ShulkerPreviewMod, box: ItemStack): List<ItemStack>? {
		val display = box[DataComponents.TOOLTIP_DISPLAY]
		if (display != null && !display.shows(DataComponents.CONTAINER)) return null
		val slots =
			when {
				box.shulkerBox != null -> shulkerSlots(box)
				mod.previewsEnderChest && box.`is`(Items.ENDER_CHEST) -> enderSlots()
				else -> null
			}
		return slots?.takeUnless { stacks -> stacks.all { it.isEmpty } }
	}

	private fun shulkerSlots(box: ItemStack): List<ItemStack>? {
		val container = box[DataComponents.CONTAINER] ?: return null
		return NonNullList.withSize(PreviewLayout.SLOTS, ItemStack.EMPTY).also(container::copyInto)
	}

	private fun enderSlots(): List<ItemStack>? =
		EnderChestTracker.contents?.map { it?.renderHandle as? ItemStack ?: ItemStack.EMPTY }

	private fun totals(mod: ShulkerPreviewMod, contents: List<ItemStack>): List<PreviewSlot> =
		StackMerger
			.merge(contents.filterNot { it.isEmpty }, ItemStack::getCount, ItemStack::isSameItemSameComponents)
			.map { PreviewSlot(it.first, mod.countLabel(it.count) ?: "") }

	private fun labelled(stack: ItemStack) = PreviewSlot(stack, null)

	private fun color(box: ItemStack): Int {
		val block = box.shulkerBox ?: return ENDER
		return block.color?.textureDiffuseColor ?: UNDYED
	}

	private val ItemStack.shulkerBox: ShulkerBoxBlock?
		get() = (item as? BlockItem)?.block as? ShulkerBoxBlock
}
