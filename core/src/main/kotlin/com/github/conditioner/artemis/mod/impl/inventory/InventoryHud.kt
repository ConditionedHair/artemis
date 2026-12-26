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
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class InventoryHud(private val platform: () -> GamePlatform = { ArtemisClient.platform }) :
	HudMod({ ScreenPosition(0.0, 0.5, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	enum class Source(override val label: String) : Labeled {
		PLAYER("Player"),
		ENDER_CHEST("Ender Chest"),
	}

	enum class Style(override val label: String) : Labeled {
		CUSTOM("Custom"),
		VANILLA("Vanilla"),
	}

	val inventory = settings.choice("inventory", Source.PLAYER)
	val style = settings.choice("style", Style.CUSTOM)
	val showTitle = settings.booleanAsInt("showTitle", true)
	val decorations = settings.booleanAsInt("decorations", true)
	val slotBounds = settings.booleanAsInt("slotBounds", false)
	val slotRadius = settings.double("slotRadius", 0.0)
	val slot = settings.colorStyle("slot", Color.BLACK, alpha = 96)
	val text = settings.colorStyle("text", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				ChoiceSettingControl("Inventory", inventory),
				ChoiceSettingControl("Style", style),
				BooleanSettingControl("Show Title", showTitle),
				BooleanSettingControl("Item Decorations", decorations),
				ConditionalSettingControl(BooleanSettingControl("Slot Bounds", slotBounds)) { !vanilla },
				ConditionalSettingControl(ColorSettingControl("Slot Bounds Color", slot)) {
					!vanilla && slotBounds.value
				},
				ConditionalSettingControl(SliderSettingControl("Slot Bounds Radius", slotRadius, 0.0, 8.0)) {
					!vanilla && slotBounds.value
				},
				ConditionalSettingControl(ColorSettingControl("Title Color", text)) { showTitle.value },
				ConditionalSettingControl(
					SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0)
				) {
					!vanilla
				},
				ConditionalSettingControl(ColorSettingControl("Background Color", background)) { !vanilla },
			)
		)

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
		override val id = "InventoryDisplay"
		override val displayName = "Inventory"
		override val description = "Your inventory, always on screen."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
