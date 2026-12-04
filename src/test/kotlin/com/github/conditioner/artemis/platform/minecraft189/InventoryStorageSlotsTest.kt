package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.PlayerInventory
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Test

class InventoryStorageSlotsTest {
	@Test
	fun legacyInventoryHasNoStorageSlots() {
		val inventory = object : PlayerInventory {
			override val armor = emptyList<GameItemStack>()
		}
		assertTrue(inventory.storageSlots.isEmpty())
	}

	@Test
	fun nativeStorageSnapshotsOnlyIndicesNineThroughThirtyFiveAndPreservesNulls() {
		val game = File(".cache/minecraft/client-1.8.9-mcp.jar")
		val libraries = File(".cache/minecraft/libraries").walkTopDown()
			.filter { it.extension == "jar" }.map { it.toURI().toURL() }.toList()
		val adapters = setOf(Minecraft189InventoryName, Minecraft189StackName)
		val parent = javaClass.classLoader
		val loader = object : URLClassLoader((listOf(game.toURI().toURL()) + libraries).toTypedArray(), parent) {
			override fun loadClass(name: String, resolve: Boolean): Class<*> {
				if (name !in adapters) return super.loadClass(name, resolve)
				val loaded = findLoadedClass(name)
				val type = loaded ?: parent.getResourceAsStream(name.replace('.', '/') + ".class")!!.use {
					val bytes = it.readBytes()
					defineClass(name, bytes, 0, bytes.size)
				}
				if (resolve) resolveClass(type)
				return type
			}
		}
		loader.use {
			loader.loadClass("net.minecraft.init.Bootstrap").getMethod("register").invoke(null)
			val inventoryType = loader.loadClass("net.minecraft.entity.player.InventoryPlayer")
			val inventory = inventoryType.constructors.single().newInstance(null)
			@Suppress("UNCHECKED_CAST")
			val main = inventoryType.getField("mainInventory").get(inventory) as Array<Any?>
			val itemType = loader.loadClass("net.minecraft.item.Item")
			val item = itemType.getConstructor().newInstance()
			val stackType = loader.loadClass("net.minecraft.item.ItemStack")
			val constructor = stackType.getConstructor(itemType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
			fun stack(count: Int) = constructor.newInstance(item, count, 0)
			main[0] = stack(64)
			main[8] = stack(63)
			main[9] = stack(3)
			main[11] = stack(0)
			main[35] = stack(7)
			val adapter = loader.loadClass(Minecraft189InventoryName).getConstructor(inventoryType)
				.newInstance(inventory) as PlayerInventory
			val slots = adapter.storageSlots
			assertEquals(27, slots.size)
			assertEquals(3, slots[0]!!.count)
			assertNull(slots[1])
			assertNull(slots[2])
			assertEquals(7, slots[26]!!.count)
			stackType.getField("stackSize").setInt(main[9], 10)
			assertEquals(3, slots[0]!!.count)
			assertEquals(10, adapter.storageSlots[0]!!.count)
			main[9] = null
			assertNull(adapter.storageSlots[0])
		}
	}

	companion object {
		private const val Minecraft189InventoryName = "com.github.conditioner.artemis.platform.minecraft189.Minecraft189Inventory"
		private const val Minecraft189StackName = "com.github.conditioner.artemis.platform.minecraft189.Minecraft189ItemStack"
	}
}
