package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class InventoryHud(private val platform: () -> GamePlatform = { ArtemisClient.platform }) :
	HudMod({ ScreenPosition(ScreenPosition.INSET_X, 0.5, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	enum class Source(override val label: String) : Labeled {
		PLAYER("Player"),
		ENDER_CHEST("Ender Chest"),
	}

	enum class Style(override val label: String) : Labeled {
		CUSTOM("Custom"),
		VANILLA("Vanilla"),
	}

	val inventory = settings.choice("inventory", Source.PLAYER, "Inventory")
	val style = settings.choice("style", Style.CUSTOM, "Style")
	val showTitle = settings.booleanAsInt("showTitle", true, "Show Title")
	val decorations = settings.booleanAsInt("decorations", true, "Item Decorations")
	val slotBounds = settings.booleanAsInt("slotBounds", false, "Slot Bounds") { !vanilla }
	val slot =
		settings.colorStyle("slot", colorScheme.black, "Slot Bounds Color", alpha = 96) { !vanilla && slotBounds.value }
	val slotRadius =
		settings.double("slotRadius", 0.0, "Slot Bounds Radius", 0.0..8.0) { !vanilla && slotBounds.value }
	val text = settings.colorStyle("text", colorScheme.white, "Title Color") { showTitle.value }

	init {
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0) { !vanilla }
		settings.show(background, "Background Color") { !vanilla }
	}

	override val formerPosition get() = ScreenPosition(0.0, 0.5, ScreenPosition.Anchor.TOP_LEFT)

	private val vanilla get() = style.value == Style.VANILLA
	private val titled get() = showTitle.value
	private val enderChest get() = inventory.value == Source.ENDER_CHEST

	private val examples by lazy(LazyThreadSafetyMode.NONE) {
		val items = platform().items
		List(InventoryLayout.SIZE) { index ->
			when (index) {
				0 -> items.createStack("minecraft:diamond", 32)
				1 -> items.createStack("minecraft:enchanted_book")
				9 -> items.createStack("minecraft:golden_apple", 8)
				11 -> items.createStack("minecraft:diamond_pickaxe")
				else -> null
			}
		}
	}

	internal fun slots(): List<GameItemStack?> {
		val source = if (enderChest) EnderChestTracker.contents
		else platform().player?.inventory?.storageSlots
		val selected = if (showPreview && source.orEmpty().all { it == null }) examples else source.orEmpty()
		return List(InventoryLayout.SIZE) { selected.getOrNull(it) }
	}

	override fun Canvas.render() {
		if (vanilla) drawContainer() else drawBackground()
		if (titled) text(if (enderChest) "Ender Chest" else "Inventory", 8.0, 6.0, text)
		val bounds = !vanilla && slotBounds.value
		val radius = slotRadius.value.coerceIn(0.0, 8.0)
		val color = slot.resolve()
		slots().forEachIndexed { index, stack ->
			val cell = InventoryLayout.slot(index, vanilla, titled)
			if (bounds) rectangle(cell.x, cell.y, 16.0, 16.0, color, radius)
			if (stack != null) item(stack.renderHandle, cell.x, cell.y, decorations.value)
		}
	}

	private fun Canvas.drawContainer() {
		val texture = platform().resourceLocation("minecraft:textures/gui/container/generic_54.png")
		val header = if (titled) 17.0 else 7.0
		fun strip(y: Double, v: Double, height: Double) =
			image(texture, 0.0, y, 176.0, height, 0.0, v, 176.0, height, 256.0, 256.0)
		strip(0.0, 0.0, header)
		strip(header, 17.0, 54.0)
		strip(header + 54.0, 215.0, 7.0)
	}

	override val width get() = InventoryLayout.WIDTH
	override val height get() = InventoryLayout.height(vanilla, titled)

	companion object : ModDescriptor {
		override val id = "Inventory"
		override val previousIds = listOf("InventoryDisplay")
		override val displayName = "Inventory"
		override val description = "Your inventory or Ender Chest, always on screen."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
