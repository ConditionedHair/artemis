package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.inventory.EnderChestTracker
import com.github.conditioner.artemis.platform.EnderChestSource
import com.github.conditioner.artemis.platform.EnderChestWindow
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiChest
import net.minecraft.client.resources.I18n
import net.minecraft.init.Blocks
import net.minecraft.inventory.ContainerChest
import net.minecraft.inventory.InventoryEnderChest
import net.minecraft.item.Item
import net.minecraft.util.MovingObjectPosition

internal object Minecraft189EnderChest : EnderChestSource {
	override val world: Any?
		get() = Minecraft.getMinecraft().theWorld

	override fun window(screen: Any?): EnderChestWindow? {
		val container = (screen as? GuiChest)?.inventorySlots as? ContainerChest ?: return null
		val inventory = container.lowerChestInventory
		return EnderChestWindow(
			container,
			inventory.sizeInventory,
			inventory is InventoryEnderChest,
			inventory.name == I18n.format("container.enderchest"),
		) {
			List(inventory.sizeInventory) { slot ->
				inventory.getStackInSlot(slot)?.takeIf {
					it.stackSize > 0 && it.item != Item.getItemFromBlock(Blocks.air)
				}?.let { Minecraft189ItemStack(it.copy()) }
			}
		}
	}

	fun onUse() {
		val minecraft = Minecraft.getMinecraft()
		val world = minecraft.theWorld ?: return
		val player = minecraft.thePlayer ?: return
		val hit = minecraft.objectMouseOver
		EnderChestTracker.useTarget(
			minecraft.currentScreen == null &&
				!player.isUsingItem &&
				hit?.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK &&
				world.getBlockState(hit.blockPos).block === Blocks.ender_chest &&
				!world.getBlockState(hit.blockPos.up()).block.isNormalCube &&
				(!player.isSneaking || player.heldItem == null)
		)
	}
}
