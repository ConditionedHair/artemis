package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.platform.*
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Test

class InventoryHudTest {
	@Test fun layoutRetainsAllSlotPositionsAndFitsBothBackgrounds() {
		for (vanilla in listOf(false, true)) for (titled in listOf(false, true)) {
			val slots = (0 until 27).map { InventoryLayout.slot(it, vanilla, titled) }
			assertEquals(27, slots.distinct().size)
			assertEquals(8.0, slots.first().x, 0.0)
			assertEquals(152.0, slots.last().x, 0.0)
			assertEquals(36.0, slots.last().y - slots.first().y, 0.0)
			assertTrue(slots.all { it.x + 16 <= InventoryLayout.WIDTH && it.y + 16 <= InventoryLayout.height(vanilla, titled) })
		}
	}

	@Test fun playerAndChestSourcesKeepHolesAndSwitchImmediately() {
		val platform = Platform()
		val stack = Stack()
		var storage = List<GameItemStack?>(27) { if (it == 11) stack else null }
		platform.player = object : GamePlayer {
			override val inventory = object : PlayerInventory {
				override val armor = emptyList<GameItemStack>()
				override val storageSlots get() = storage
			}
		}
		val hud = InventoryHud { platform }
		assertSame(stack, hud.slots()[11])
		assertNull(hud.slots()[0])
		storage = emptyList()
		assertTrue(hud.slots().all { it == null })
		hud.settings["inventory"] = 1
		assertTrue(hud.slots().all { it == null })
		platform.enderChestContents = listOf(stack)
		assertSame(stack, hud.slots()[0])
		assertNull(hud.slots()[11])
		platform.enderChestContents = null
		assertTrue(hud.slots().all { it == null })
		assertEquals(0, platform.created)
	}

	@Test fun examplesAreEditorOnlyAndNeverReplaceNonemptyContents() {
		val platform = Platform()
		val hud = InventoryHud { platform }
		hud.settings["inventory"] = 1
		assertTrue(hud.slots().all { it == null })
		hud.showPreview = true
		assertEquals(4, hud.slots().filterNotNull().size)
		assertEquals(4, platform.created)
		hud.slots()
		assertEquals(4, platform.created)
		val live = Stack()
		platform.enderChestContents = List(27) { if (it == 26) live else null }
		assertEquals(listOf(live), hud.slots().filterNotNull())
		platform.enderChestContents = List(27) { null }
		hud.showPreview = false
		assertTrue(hud.slots().all { it == null })
	}

	@Test fun backgroundTitleAndDecorationsSettingsBuildWithoutGameLinkage() {
		val hud = InventoryHud { Platform() }
		assertEquals(176.0, hud.width, 0.0)
		assertEquals(80.0, hud.height, 0.0)
		hud.settings["showtitle"] = 0
		assertEquals(66.0, hud.height, 0.0)
		hud.settings["slotbounds"] = 1
		hud.settings["slotradius"] = 3.0
		hud.buildContent(ElementGroup("custom", 0.0, 0.0, 1.0, 1.0, java.awt.Color.WHITE))
		hud.settings["style"] = 1
		assertEquals(68.0, hud.height, 0.0)
		hud.buildContent(ElementGroup("vanilla", 0.0, 0.0, 1.0, 1.0, java.awt.Color.WHITE))
		hud.settings["showtitle"] = 1
		assertEquals(78.0, hud.height, 0.0)
		assertFalse(hud.settings.getBoolean("enabled"))
	}

	@Test fun treeKeepsItemsInTheirSlotsAndHidesCustomBoundsInVanillaStyle() {
		val platform = Platform()
		platform.enderChestContents = List(27) { if (it == 26) Stack() else null }
		val hud = InventoryHud { platform }
		hud.settings["inventory"] = 1
		hud.settings["slotbounds"] = 1
		fun tree(): List<DrawableElement> {
			val group = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, java.awt.Color.WHITE)
			hud.buildContent(group)
			return group.updateAllChildren()
		}
		val custom = tree()
		assertEquals(27, custom.count { it.localName.startsWith("slot") })
		val item = custom.single { it.localName == "item26" }
		assertEquals(152.0, item.left, 0.0)
		assertEquals(56.0, item.top, 0.0)
		assertEquals(1, custom.count { it.localName == "title" })
		hud.settings["style"] = 1
		hud.settings["showtitle"] = 0
		val native = tree()
		assertFalse(native.any { it.localName.startsWith("slot") || it.localName == "title" || it.localName == "bg" })
		assertEquals(1, native.count { it.localName == "container" })
		assertEquals(44.0, native.single { it.localName == "item26" }.top, 0.0)
	}

	@Test fun settingsRoundTripKeepsSourceStyleAndAppearance() {
		val directory = Files.createTempDirectory("inventory-settings").toFile()
		try {
			val hud = InventoryHud { Platform() }
			hud.settings["inventory"] = 1
			hud.settings["style"] = 1
			hud.settings["scale"] = 1.5
			hud.settings["slotradius"] = 7.0
			hud.settings["textcolor"] = java.awt.Color.PINK
			fun loaded(mod: InventoryHud) = object : LoadedMod<InventoryHud> {
				override val mod = mod
				override val id = mod.id
				override val displayName = mod.displayName
				override val supportedVersions = mod.supportedVersions
			}
			ModSettingsStore.saveSettings(directory.toPath(), loaded(hud))
			val fresh = InventoryHud { Platform() }
			fresh.settings = ModSettingsStore.loadSettings(directory.toPath(), loaded(fresh), fresh.settings.asMap())
			assertEquals(hud.settings.asMap() - "position", fresh.settings.asMap() - "position")
			val position = fresh.settings.get("position", ScreenPosition::class.java)
			assertEquals(0.5, position.y, 0.0)
		} finally { directory.deleteRecursively() }
	}

	@Test fun shippedHudConstructsWithoutMinecraft() {
		val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
		URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
			val type = loader.loadClass("com.github.conditioner.artemis.mod.impl.inventory.InventoryHud")
			assertEquals(176.0, type.getMethod("getWidth").invoke(type.getConstructor().newInstance()))
		}
	}

	private class Stack : GameItemStack {
		override val renderHandle = Any()
		override val durability = 0
		override val maxDurability = 0
	}

	private class Platform : GamePlatform() {
		override var player: GamePlayer? = null
		override var enderChestContents: List<GameItemStack?>? = null
		var created = 0
		override val items = object : GameItems {
			override fun createStack(id: String, count: Int, damage: Int): GameItemStack { created++; return Stack() }
		}
		override val window: GameWindow get() = error("Not needed")
		override val renderer: GuiRenderer get() = error("Not needed")
		override val font: FontRenderer get() = error("Not needed")
		override val transformers = emptyList<ClassTransformer>()
		override val currentScreen: Any? = null
		override val scaledWidth = 450.0
		override val scaledHeight = 253.125
		override val displayWidth = 800
		override val displayHeight = 480
		override val mouseX = 0.0
		override val mouseY = 0.0
		override fun displayScreen(screen: Any?) = error("Not needed")
		override fun openClientScreen() = error("Not needed")
		override fun pollMouseWheel() = 0
		override fun resourceLocation(path: String): Any = path
		override fun loadTexture(name: String, image: BufferedImage): Any = error("Not needed")
	}
}
