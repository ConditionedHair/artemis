package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.PlayerInventory
import net.minecraft.entity.player.InventoryPlayer
import net.minecraft.init.Blocks
import net.minecraft.item.Item
import net.minecraft.item.ItemStack

class Minecraft189Inventory(private val inventory: InventoryPlayer) : PlayerInventory {
	override val armor: List<GameItemStack>
		get() = equippedArmor.filterNotNull()

	override val equippedArmor: List<GameItemStack?>
		get() = List(4) { inventory.armorInventory.getOrNull(it).asGameStack() }

	override val storageSlots: List<GameItemStack?>
		get() = List(27) { inventory.mainInventory.getOrNull(it + 9).asGameStack(copy = true) }

	override val mainHand: GameItemStack?
		get() = inventory.getCurrentItem().asGameStack()

	override val items: List<GameItemStack>
		get() =
			(inventory.mainInventory.asSequence() + inventory.armorInventory.asSequence())
				.mapNotNull { it.asGameStack() }
				.toList()

	private fun ItemStack?.asGameStack(copy: Boolean = false): GameItemStack? =
		this?.takeIf { it.stackSize > 0 && it.item != Item.getItemFromBlock(Blocks.air) }
			?.let { Minecraft189ItemStack(if (copy) it.copy() else it) }
}
