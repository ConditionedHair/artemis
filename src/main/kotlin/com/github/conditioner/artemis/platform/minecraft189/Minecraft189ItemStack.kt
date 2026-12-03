package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import net.minecraft.item.Item
import net.minecraft.item.ItemStack

class Minecraft189ItemStack(private val stack: ItemStack) : GameItemStack {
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
