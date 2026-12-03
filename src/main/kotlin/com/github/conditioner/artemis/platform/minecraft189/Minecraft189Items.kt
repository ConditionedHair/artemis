package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import net.minecraft.item.Item
import net.minecraft.item.ItemStack

class Minecraft189Items : GameItems {
    override fun createStack(id: String, count: Int, damage: Int): GameItemStack {
        require(count > 0) { "Item count must be positive" }
        require(damage >= 0) { "Item damage must not be negative" }
        val item = requireNotNull(Item.getByNameOrId(id)) { "Unknown item: $id" }
        return Minecraft189ItemStack(ItemStack(item, count, damage))
    }
}
