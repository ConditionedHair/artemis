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
	HudMod(defaults(), sections()), ModDescriptor {
	private val vanilla get() = settings.getInt("style") == 1
	private val titled get() = settings.getInt("showtitle") == 1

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
		val bounds = !vanilla && settings.getInt("slotbounds") == 1
		val radius = settings.getDouble("slotradius").coerceIn(0.0, 8.0)
		val color = if (settings.getBoolean("slotchroma"))
			HudElements.chroma(0.0, 0.0, settings.getInt("slotalpha"), 4000)
		else HudElements.withAlpha(settings.get("slotcolor", Color::class.java), settings.getInt("slotalpha"))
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
	override val displayName = "Inventory"
	override val id = "InventoryDisplay"
	override val supportedVersions get() = arrayOf("1.8.9")

	companion object {
		private fun defaults(): Map<String, Any> = mapOf(
			"position" to ScreenPosition(0.0, 0.5, ScreenPosition.Anchor.TOP_LEFT),
			"inventory" to 0, "style" to 0, "showtitle" to 1, "slotbounds" to 0,
			"slotradius" to 0.0, "slotcolor" to Color.BLACK, "slotalpha" to 96, "slotchroma" to false,
			"decorations" to 1, "textcolor" to Color.WHITE, "textalpha" to 255, "textchroma" to false,
			"backgroundcolor" to Color.BLACK, "backgroundalpha" to 128, "backgroundchroma" to false,
		)

		private fun sections(): List<SettingsSection> = listOf(SettingsGroup(
			8.0,
			ChoiceSettingControl("Inventory", 15.0, "inventory", "Player", "Ender Chest"),
			ChoiceSettingControl("Style", 15.0, "style", "Custom", "Vanilla"),
			BooleanSettingControl("Show Title", "showtitle"),
			BooleanSettingControl("Item Decorations", "decorations"),
			ConditionalSettingControl(BooleanSettingControl("Slot Bounds", "slotbounds"), "style", 0),
			ConditionalSettingControl(ConditionalSettingControl(
				ColorSettingControl("Slot Bounds Color", "slotcolor", "slotalpha", "slotchroma"), "slotbounds", 1,
			), "style", 0),
			ConditionalSettingControl(ConditionalSettingControl(
				SliderSettingControl("Slot Bounds Radius", "slotradius", 0.0, 8.0), "slotbounds", 1,
			), "style", 0),
			ConditionalSettingControl(ColorSettingControl("Title Color", "textcolor", "textalpha", "textchroma"), "showtitle", 1),
			ConditionalSettingControl(SliderSettingControl("Background Radius", "backgroundradius", 0.0, 16.0), "style", 0),
			ConditionalSettingControl(ColorSettingControl("Background Color", "backgroundcolor", "backgroundalpha", "backgroundchroma"), "style", 0),
		))
	}
}
