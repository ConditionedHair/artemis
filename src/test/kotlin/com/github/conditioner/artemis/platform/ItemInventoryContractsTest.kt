package com.github.conditioner.artemis.platform

import org.junit.Assert.*
import org.junit.Test

class ItemInventoryContractsTest {
    @Test
    fun existingStackImplementationsHaveSafeIdentityDefaults() {
        val stack = Stack()
        assertEquals("", stack.registryName)
        assertEquals("", stack.displayName)
        assertEquals(1, stack.count)
        assertEquals(0, stack.metadata)
        assertFalse(stack.hasSubtypes)
    }

    @Test
    fun displayNameFallsBackToRegistryName() {
        val stack =
            object : GameItemStack {
                override val renderHandle = Any()
                override val durability = 0
                override val maxDurability = 0
                override val registryName = "minecraft:stone"
            }
        assertEquals("minecraft:stone", stack.displayName)
    }

    @Test
    fun legacyInventoriesExposeFourSlotsAndTrackChanges() {
        val boots = Stack()
        val leggings = Stack()
        val inventory = Inventory(listOf(boots, leggings))
        assertEquals(listOf(boots, leggings, null, null), inventory.equippedArmor)
        assertNull(inventory.mainHand)
        assertEquals(listOf(boots, leggings), inventory.items)

        inventory.armor = emptyList()
        assertEquals(listOf(null, null, null, null), inventory.equippedArmor)
        assertTrue(inventory.items.isEmpty())
    }

    @Test
    fun legacySlotFallbackIsAlwaysExactlyFourEntries() {
        val inventory = Inventory(List(5) { Stack() })
        assertEquals(inventory.armor.take(4), inventory.equippedArmor)
    }

    @Test
    fun defaultItemsIncludeAvailableHandAndArmorStacksOnce() {
        val held = Stack()
        val helmet = Stack()
        val inventory =
            object : PlayerInventory {
                override val armor = listOf(helmet)
                override val mainHand = held
            }
        assertEquals(listOf(held, helmet), inventory.items)
    }

    private class Stack : GameItemStack {
        override val renderHandle = Any()
        override val durability = 0
        override val maxDurability = 0
    }

    private class Inventory(override var armor: List<GameItemStack>) : PlayerInventory
}
