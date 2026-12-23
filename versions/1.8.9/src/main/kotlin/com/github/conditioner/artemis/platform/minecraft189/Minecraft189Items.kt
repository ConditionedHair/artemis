package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.PlayerInventory
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.entity.player.InventoryPlayer
import net.minecraft.init.Blocks
import net.minecraft.item.Item
import net.minecraft.item.ItemStack

internal object Minecraft189Items : GameItems {
	override fun createStack(id: String, count: Int, damage: Int): GameItemStack {
		require(count > 0) { "Item count must be positive" }
		require(damage >= 0) { "Item damage must not be negative" }
		val item = requireNotNull(Item.getByNameOrId(id)) { "Unknown item: $id" }
		return Minecraft189ItemStack(ItemStack(item, count, damage))
	}
}

internal class Minecraft189Player(player: EntityPlayer) : GamePlayer {
	override val inventory: PlayerInventory = Minecraft189Inventory(player.inventory)
}

private class Minecraft189Inventory(private val inventory: InventoryPlayer) : PlayerInventory {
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

internal class Minecraft189ItemStack(private val stack: ItemStack) : GameItemStack {
	override val renderHandle: Any
		get() = stack

	override val registryName: String
		get() = Item.itemRegistry.getNameForObject(stack.item)?.toString().orEmpty()

	override val displayName: String
		get() = stack.displayName

	override val count: Int
		get() = stack.stackSize

	override val metadata: Int
		get() = stack.metadata

	override val hasSubtypes: Boolean
		get() = stack.hasSubtypes

	override val maxDurability: Int
		get() = stack.maxDamage

	override val durability: Int
		get() = (stack.maxDamage - stack.itemDamage).coerceAtLeast(0)
}
