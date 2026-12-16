package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.PlayerInventory
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack

internal object Minecraft12110Items : GameItems {
	override fun createStack(id: String, count: Int, damage: Int): GameItemStack {
		require(count > 0) { "Item count must be positive" }
		require(damage >= 0) { "Item damage cannot be negative" }
		val location = requireNotNull(ResourceLocation.tryParse(id)) { "Invalid item ID: $id" }
		val item = BuiltInRegistries.ITEM.getOptional(location).orElseThrow {
			IllegalArgumentException("Unknown item ID: $id")
		}
		val stack = ItemStack(item, count)
		if (stack.isDamageableItem) stack.damageValue = damage
		return Minecraft12110ItemStack(stack)
	}
}

internal class Minecraft12110Player(player: LocalPlayer) : GamePlayer {
	override val inventory: PlayerInventory = Minecraft12110Inventory(player)
}

private class Minecraft12110Inventory(private val player: LocalPlayer) : PlayerInventory {
	override val armor: List<GameItemStack> get() = equippedArmor.filterNotNull()
	override val equippedArmor: List<GameItemStack?>
		get() = armorSlots.map { player.getItemBySlot(it).asGameStack() }
	override val mainHand: GameItemStack? get() = player.mainHandItem.asGameStack()
	override val storageSlots: List<GameItemStack?>
		get() = player.inventory.nonEquipmentItems.drop(Inventory.getSelectionSize()).map { it.asGameStack() }
	override val items: List<GameItemStack>
		get() = player.inventory.nonEquipmentItems.mapNotNull { it.asGameStack() } + armor

	private fun ItemStack.asGameStack(): GameItemStack? =
		if (isEmpty) null else Minecraft12110ItemStack(this)

	private companion object {
		val armorSlots = listOf(EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD)
	}
}

internal class Minecraft12110ItemStack(private val stack: ItemStack) : GameItemStack {
	override val renderHandle: Any get() = stack
	override val durability: Int get() = (maxDurability - stack.damageValue).coerceAtLeast(0)
	override val maxDurability: Int get() = stack.maxDamage
	override val registryName: String get() = BuiltInRegistries.ITEM.getKey(stack.item).toString()
	override val displayName: String get() = stack.hoverName.string
	override val count: Int get() = stack.count
}
