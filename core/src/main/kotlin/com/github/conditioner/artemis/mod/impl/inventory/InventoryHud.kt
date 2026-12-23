package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.ui.element.ContainerBackgroundElement
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.ItemElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.hud.HudElements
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
		val source = if (enderChest) platform().enderChestContents
		else platform().player?.inventory?.storageSlots
		val selected = if (showPreview && source.orEmpty().all { it == null }) examples else source.orEmpty()
		return List(InventoryLayout.SIZE) { selected.getOrNull(it) }
	}

	override fun buildContent(group: ElementGroup) {
		if (vanilla) group.addChild(ContainerBackgroundElement(
			platform().resourceLocation("minecraft:textures/gui/container/generic_54.png"), titled,
		)) else HudElements.addBackground(this, group)
		if (titled) group.addChild(HudElements.text(
			text, if (enderChest) "Ender Chest" else "Inventory", 8.0, 6.0,
		) as DrawableElement)
		val bounds = !vanilla && slotBounds.value
		val radius = slotRadius.value.coerceIn(0.0, 8.0)
		val color = slot.resolve()
		slots().forEachIndexed { index, stack ->
			val cell = InventoryLayout.slot(index, vanilla, titled)
			if (bounds) group.addChild(if (radius == 0.0)
				RectangleElement(cell.x, cell.y, 16.0, 16.0, color)
			else RoundedRectangleElement(cell.x, cell.y, 16.0, 16.0, radius, color))
			if (stack != null) group.addChild(ItemElement(
				cell.x, cell.y, stack.renderHandle, decorations.value,
			))
		}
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
