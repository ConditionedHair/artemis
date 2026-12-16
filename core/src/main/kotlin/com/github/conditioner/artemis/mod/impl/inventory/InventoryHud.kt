package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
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

/** Player storage or a session-only snapshot of the last opened Ender Chest. */
class InventoryHud(private val platform: () -> GamePlatform = { ArtemisClient.platform }) :
	HudMod(defaults(), sections()), ModDescriptor by Companion {
	private val vanilla get() = settings.getInt("style") == 1
	private val titled get() = settings.getInt("showTitle") == 1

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
		val source = if (settings.getInt("inventory") == 1) platform().enderChestContents
		else platform().player?.inventory?.storageSlots
		// Only editor previews use examples. A known-empty chest stays empty during normal play.
		val selected = if (showPreview && source.orEmpty().all { it == null }) examples else source.orEmpty()
		return List(InventoryLayout.SIZE) { selected.getOrNull(it) }
	}

	override fun buildContent(group: ElementGroup) {
		if (vanilla) group.addChild(ContainerBackgroundElement(
			platform().resourceLocation("minecraft:textures/gui/container/generic_54.png"), titled,
		)) else HudElements.addBackground(this, group)
		if (titled) group.addChild(HudElements.text(
			settings, "title", if (settings.getInt("inventory") == 1) "Ender Chest" else "Inventory",
			8.0, 6.0, "text",
		) as DrawableElement)
		val bounds = !vanilla && settings.getInt("slotBounds") == 1
		val radius = settings.getDouble("slotRadius").coerceIn(0.0, 8.0)
		val color = if (settings.getBoolean("slotChroma"))
			HudElements.chroma(0.0, 0.0, settings.getInt("slotAlpha"), 4000)
		else HudElements.withAlpha(settings.get("slotColor", Color::class.java), settings.getInt("slotAlpha"))
		slots().forEachIndexed { index, stack ->
			val slot = InventoryLayout.slot(index, vanilla, titled)
			if (bounds) group.addChild(if (radius == 0.0)
				RectangleElement("slot$index", slot.x, slot.y, 16.0, 16.0, color)
			else RoundedRectangleElement("slot$index", slot.x, slot.y, 16.0, 16.0, radius, color))
			if (stack != null) group.addChild(ItemElement(
				"item$index", slot.x, slot.y, stack.renderHandle, settings.getInt("decorations") == 1,
			))
		}
	}

	override val width get() = InventoryLayout.WIDTH
	override val height get() = InventoryLayout.height(vanilla, titled)


	companion object : ModDescriptor {
		override val displayName = "Inventory"
		override val id = "InventoryDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		private fun defaults(): Map<String, Any> = mapOf(
			"position" to ScreenPosition(0.0, 0.5, ScreenPosition.Anchor.TOP_LEFT),
			"inventory" to 0, "style" to 0, "showTitle" to 1, "slotBounds" to 0,
			"slotRadius" to 0.0, "slotColor" to Color.BLACK, "slotAlpha" to 96, "slotChroma" to false,
			"decorations" to 1, "textColor" to Color.WHITE, "textAlpha" to 255, "textChroma" to false,
			"backgroundColor" to Color.BLACK, "backgroundAlpha" to 128, "backgroundChroma" to false,
		)

		private fun sections(): List<SettingsSection> = listOf(SettingsGroup(
			8.0,
			ChoiceSettingControl("Inventory", 15.0, "inventory", "Player", "Ender Chest"),
			ChoiceSettingControl("Style", 15.0, "style", "Custom", "Vanilla"),
			BooleanSettingControl("Show Title", "showTitle"),
			BooleanSettingControl("Item Decorations", "decorations"),
			ConditionalSettingControl(BooleanSettingControl("Slot Bounds", "slotBounds"), "style", 0),
			ConditionalSettingControl(ConditionalSettingControl(
				ColorSettingControl("Slot Bounds Color", "slotColor", "slotAlpha", "slotChroma"), "slotBounds", 1,
			), "style", 0),
			ConditionalSettingControl(ConditionalSettingControl(
				SliderSettingControl("Slot Bounds Radius", "slotRadius", 0.0, 8.0), "slotBounds", 1,
			), "style", 0),
			ConditionalSettingControl(ColorSettingControl("Title Color", "textColor", "textAlpha", "textChroma"), "showTitle", 1),
			ConditionalSettingControl(SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0), "style", 0),
			ConditionalSettingControl(ColorSettingControl("Background Color", "backgroundColor", "backgroundAlpha", "backgroundChroma"), "style", 0),
		))
	}
}
