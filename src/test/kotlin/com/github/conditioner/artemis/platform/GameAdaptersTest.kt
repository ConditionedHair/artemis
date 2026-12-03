package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.feature.armor.ArmorHud
import com.github.conditioner.artemis.feature.borderless.BorderlessWindowMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage
import org.junit.Assert.*
import org.junit.Test

class GameAdaptersTest {
    @Test
    fun durabilityFractionsAreFiniteAndClamped() {
        assertEquals(0.75, Stack(75, 100).durabilityFraction, 0.0)
        assertEquals(1.0, Stack(0, 0).durabilityFraction, 0.0)
        assertEquals(0.0, Stack(-1, 100).durabilityFraction, 0.0)
        assertEquals(1.0, Stack(101, 100).durabilityFraction, 0.0)
    }

    @Test
    fun armorOutsideAWorldIsEmptyAndDoesNotCreatePreviewItems() {
        val platform = Platform()
        val hud = ArmorHud { platform }
        assertEquals(0.0, hud.height, 0.0)
        assertTrue(platform.created.isEmpty())
    }

    @Test
    fun previewWorksBeforeTheFirstRenderAndIsCreatedOnlyOnce() {
        val platform = Platform()
        val hud = ArmorHud { platform }
        hud.showPreview = true
        assertEquals(16.0, hud.height, 0.0)
        assertEquals(16.0, hud.height, 0.0)
        assertEquals(
            listOf(
                "minecraft:diamond_helmet",
                "minecraft:diamond_chestplate",
                "minecraft:diamond_leggings",
                "minecraft:diamond_boots",
                "minecraft:diamond_sword",
            ),
            platform.created.map { it.first },
        )
        assertEquals(listOf(0, 0, 0, 0, 0), platform.created.map { it.second })
    }

    @Test
    fun armorTracksInventoryChangesAndPlayerReplacementWithoutCaching() {
        val platform = Platform()
        val hud = ArmorHud { platform }
        val inventory = Inventory(listOf(Stack(80, 100)))
        platform.player = Player(inventory)
        assertEquals(16.0, hud.height, 0.0)
        inventory.armor = listOf(Stack(80, 100), Stack(50, 100))
        assertEquals(37.0, hud.width, 0.0)
        platform.player = Player(Inventory(listOf(Stack(20, 100))))
        assertEquals(16.0, hud.height, 0.0)
        platform.player = null
        assertEquals(0.0, hud.height, 0.0)
        assertTrue(platform.created.isEmpty())
    }

    @Test
    fun equippedItemsTakePrecedenceOverPreview() {
        val platform = Platform()
        platform.player = Player(Inventory(listOf(Stack(80, 100))))
        val hud = ArmorHud { platform }
        hud.showPreview = true
        assertEquals(16.0, hud.height, 0.0)
        assertTrue(platform.created.isEmpty())
    }

    @Test
    fun borderlessTransitionsOnceAndRestoresLatestWindowedBounds() {
        val window = Window()
        val mod = BorderlessWindowMod { window }
        mod.onTick(TickEvent())
        val moved = WindowBounds(30, 40, 900, 600)
        window.bounds = moved
        mod.onTick(TickEvent())
        window.isFullscreen = true
        mod.onTick(TickEvent())
        mod.onTick(TickEvent())
        assertEquals(1, window.enters)
        assertTrue(window.restored.isEmpty())
        window.isFullscreen = false
        mod.onTick(TickEvent())
        mod.onTick(TickEvent())
        assertEquals(listOf(moved), window.restored)
    }

    @Test
    fun enablingWhileFullscreenDoesNotRestoreZeroSizedBounds() {
        val window = Window()
        val initial = window.bounds
        window.isFullscreen = true
        val mod = BorderlessWindowMod { window }
        mod.onTick(TickEvent())
        window.isFullscreen = false
        mod.onTick(TickEvent())
        assertEquals(listOf(initial), window.restored)
    }

    @Test
    fun armorResetsLegacySettingsOnceAndPreservesNewSettings() {
        val hud = ArmorHud { Platform() }
        hud.settings =
            com.github.conditioner.artemis.mod.ModSettings(
                mapOf("actualdurability" to 1, "enabled" to true)
            )
        assertEquals(0, hud.settings.getInt("extrainfo"))
        assertEquals(1, hud.settings.getInt("mainhand"))
        assertFalse(hud.settings.getBoolean("enabled"))
        hud.settings["direction"] = 1
        val saved = hud.settings
        hud.settings = saved
        assertSame(saved, hud.settings)
        assertEquals(1, hud.settings.getInt("direction"))
    }

    @Test
    fun armorFiltersActualSlotsReversesAndCountsItemsWithoutMatchingToolDamage() {
        val platform = Platform()
        val boots = Stack(90, 100, "minecraft:diamond_boots")
        val helmet = Stack(50, 100, "minecraft:diamond_helmet")
        val bow = Stack(10, 100, "minecraft:bow")
        val inventory =
            object : PlayerInventory {
                override val armor = listOf(boots, helmet)
                override val equippedArmor = listOf(boots, null, null, helmet)
                override val mainHand = bow
                override val items =
                    listOf(
                        boots,
                        helmet,
                        bow,
                        Stack(80, 100, "minecraft:bow"),
                        Stack(0, 0, "minecraft:arrow", 32),
                        Stack(0, 0, "minecraft:arrow", 16),
                    )
            }
        platform.player = Player(inventory)
        val hud = ArmorHud { platform }
        hud.settings["helmet"] = 0
        hud.settings["extrainfo"] = 4
        hud.settings["heldcount"] = 1
        val entries = hud.entries()
        assertEquals(listOf(boots, bow), entries.map { it.stack })
        assertEquals(listOf("1", "2"), entries.map { it.text })
        assertEquals("48", entries.last().count)
        hud.settings["arrowcount"] = 0
        assertEquals("2", hud.entries().last().count)
        hud.settings["reversed"] = 1
        assertEquals(listOf(bow, boots), hud.entries().map { it.stack })
    }

    @Test
    fun armorDefaultDoesNotEnumerateInventoryWithoutCountInformationOrBow() {
        val platform = Platform()
        platform.player =
            Player(
                object : PlayerInventory {
                    override val armor = listOf(Stack(1, 100))
                    override val items: List<GameItemStack>
                        get() = error("Unneeded inventory scan")
                }
            )
        val hud = ArmorHud { platform }
        assertEquals(1, hud.entries().size)
        assertEquals(16.0, hud.width, 0.0)
    }

    @Test
    fun armorPercentRoundsUpAndNonDamageableItemsHaveNoDurabilityText() {
        val platform = Platform()
        platform.player =
            Player(
                object : PlayerInventory {
                    override val armor = emptyList<GameItemStack>()
                    override val mainHand = Stack(1, 300, "minecraft:bow")
                }
            )
        val hud = ArmorHud { platform }
        hud.settings["extrainfo"] = 2
        assertEquals("1%", hud.entries().single().text)
        platform.player =
            Player(
                object : PlayerInventory {
                    override val armor = emptyList<GameItemStack>()
                    override val mainHand = Stack(0, 0, "minecraft:stone")
                }
            )
        assertEquals("", hud.entries().single().text)
    }

    private class Stack(
        override val durability: Int,
        override val maxDurability: Int,
        override val registryName: String = "minecraft:test",
        override val count: Int = 1,
    ) : GameItemStack {
        override val renderHandle: Any = Any()
    }

    private class Player(override val inventory: PlayerInventory) : GamePlayer

    private class Inventory(override var armor: List<GameItemStack>) : PlayerInventory

    private class Window : GameWindow {
        override var isFullscreen = false
        override var bounds = WindowBounds(10, 20, 800, 480)
        var enters = 0
        val restored = mutableListOf<WindowBounds>()

        override fun enterBorderless() {
            enters++
            bounds = WindowBounds(0, 0, 1920, 1080)
        }

        override fun restoreWindow(bounds: WindowBounds) {
            restored.add(bounds)
            this.bounds = bounds
        }
    }

    private class Platform : GamePlatform() {
        override val window: GameWindow = Window()
        override var player: GamePlayer? = null
        val created = mutableListOf<Pair<String, Int>>()
        override val items =
            object : GameItems {
                override fun createStack(id: String, count: Int, damage: Int): GameItemStack {
                    created.add(id to damage)
                    return Stack(100 - damage, 100)
                }
            }
        override val renderer: GuiRenderer
            get() = error("Not needed")

        override val font: FontRenderer
            get() = error("Not needed")

        override val transformers: List<ClassTransformer> = emptyList()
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

        override fun resourceLocation(path: String): Any = error("Not needed")

        override fun loadTexture(name: String, image: BufferedImage): Any = error("Not needed")
    }
}
