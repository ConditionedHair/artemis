package com.github.conditioner.artemis.mod.impl.armor

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.mod.settings.SettingValues
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HotbarElement
import com.github.conditioner.artemis.ui.element.ItemElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.roundToInt

open class ArmorHud(private val platform: () -> GamePlatform = { ArtemisClient.platform }) :
	HudMod({ ScreenPosition(0.71, 1.0, ScreenPosition.Anchor.BOTTOM_LEFT) }),
	ModDescriptor by Companion {
	enum class Style(override val label: String) : Labeled {
		CUSTOM("Custom"),
		VANILLA("Vanilla"),
	}

	enum class Direction(override val label: String) : Labeled {
		HORIZONTAL("Horizontal"),
		VERTICAL("Vertical"),
	}

	enum class ExtraInfo(override val label: String) : Labeled {
		NONE("None"),
		DURABILITY("Durability"),
		DURABILITY_PERCENT("Durability %"),
		ITEM_NAME("Item Name"),
		ITEM_COUNT("Item Count"),
	}

	/** Missing schema is filled with 0 by the settings store; see the migration below. */
	val armorSchema = settings.int("armorSchema", 0)
	val style = settings.choice("style", Style.CUSTOM)
	val padding = settings.double("padding", 5.0)
	val direction = settings.choice("direction", Direction.HORIZONTAL)
	val reversed = settings.booleanAsInt("reversed", false)
	/** Helmet, chestplate, leggings, boots, then main hand. */
	val slotShown =
		listOf("helmet", "chestplate", "leggings", "boots", "mainHand").map { settings.booleanAsInt(it, true) }
	val decorations = settings.booleanAsInt("decorations", true)
	val arrowCount = settings.booleanAsInt("arrowCount", true)
	val heldCount = settings.booleanAsInt("heldCount", false)
	val extraInfo = settings.choice("extraInfo", ExtraInfo.NONE)
	val textPosition = settings.choice("textPosition", 1, "Left", "Right", "Above", "Below")
	val dynamicColor = settings.booleanAsInt("dynamicColor", false)
	val fullDurability = settings.colorStyle("full", Color.WHITE)
	val emptyDurability = settings.colorStyle("empty", Color(255, 85, 85))
	val text = settings.colorStyle("text", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				ChoiceSettingControl("Style", 15.0, style),
				BooleanSettingControl("Helmet", slotShown[0]),
				BooleanSettingControl("Chestplate", slotShown[1]),
				BooleanSettingControl("Leggings", slotShown[2]),
				BooleanSettingControl("Boots", slotShown[3]),
				BooleanSettingControl("Main Hand", slotShown[4]),
				ConditionalSettingControl(SliderSettingControl("Padding", padding, 0.0, 20.0)) {
					style.value == Style.CUSTOM
				},
				ChoiceSettingControl("Direction", 15.0, direction),
				BooleanSettingControl("Reversed", reversed),
				BooleanSettingControl("Item Decorations", decorations),
				BooleanSettingControl("Bow Arrow Count", arrowCount),
				BooleanSettingControl("Held Item Count", heldCount),
				ChoiceSettingControl("Extra Info", 15.0, extraInfo),
				ChoiceSettingControl("Text Position", 15.0, textPosition),
				BooleanSettingControl("Dynamic Durability Color", dynamicColor),
				ConditionalSettingControl(ColorSettingControl("Full Durability Color", fullDurability)) {
					dynamicColor.value
				},
				ConditionalSettingControl(ColorSettingControl("Empty Durability Color", emptyDurability)) {
					dynamicColor.value
				},
				ColorSettingControl("Text Color", text),
				ConditionalSettingControl(
					SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0)
				) {
					style.value == Style.CUSTOM
				},
				ConditionalSettingControl(ColorSettingControl("Background Color", background)) {
					style.value == Style.CUSTOM
				},
			)
		)

	init {
		// Files from before schema 1 are reset to defaults once, then persist schema 1.
		settings.migrate { values ->
			if (values[armorSchema.key] == 1) values
			else SettingValues(settings.defaults()).also { it[armorSchema.key] = 1 }
		}
	}

	private val examples by
		lazy(LazyThreadSafetyMode.NONE) {
			listOf("helmet", "chestplate", "leggings", "boots", "sword").map {
				platform().items.createStack("minecraft:diamond_$it")
			}
		}

	internal data class Entry(
		val stack: GameItemStack,
		val text: String,
		val count: String?,
		val color: Color?,
	)

	internal fun entries(): List<Entry> {
		val inventory = platform().player?.inventory
		val equipped = inventory?.equippedArmor.orEmpty()
		val slots = (3 downTo 0).map { equipped.getOrNull(it) } + inventory?.mainHand
		val shown = slotShown.map { it.value }
		var selected = slots.mapIndexedNotNull { i, stack ->
			if (shown[i] && stack != null) stack to (i == 4) else null
		}
		val preview = showPreview && selected.isEmpty()
		if (preview)
			selected = examples.mapIndexedNotNull { i, stack ->
				if (shown[i]) stack to (i == 4) else null
			}
		if (reversed.value) selected = selected.reversed()
		val items by lazy(LazyThreadSafetyMode.NONE) { inventory?.items.orEmpty() }
		val counts by
			lazy(LazyThreadSafetyMode.NONE) {
				items.groupingBy { countKey(it) }.fold(0) { total, stack -> total + stack.count }
			}
		fun carried(stack: GameItemStack) = if (preview) 64 else counts[countKey(stack)] ?: 0
		val arrows by
			lazy(LazyThreadSafetyMode.NONE) {
				if (preview) 64
				else items.filter { it.registryName == "minecraft:arrow" }.sumOf { it.count }
			}
		return selected.map { (stack, held) ->
			val percent = ceil(stack.durabilityFraction * 100).toInt()
			val info = extraInfo.value
			val text =
				when (info) {
					ExtraInfo.DURABILITY ->
						if (stack.maxDurability > 0) stack.durability.toString() else ""
					ExtraInfo.DURABILITY_PERCENT -> if (stack.maxDurability > 0) "$percent%" else ""
					ExtraInfo.ITEM_NAME -> stack.displayName
					ExtraInfo.ITEM_COUNT -> carried(stack).toString()
					ExtraInfo.NONE -> ""
				}
			val count =
				when {
					arrowCount.value && stack.registryName == "minecraft:bow" ->
						arrows.toString()
					heldCount.value && held ->
						carried(stack).takeIf { it > 1 }?.toString()
					else -> null
				}
			val color =
				if (
					dynamicColor.value && stack.maxDurability > 0 &&
					(info == ExtraInfo.DURABILITY || info == ExtraInfo.DURABILITY_PERCENT)
				) {
					interpolate(emptyDurability.resolve(), fullDurability.resolve(), percent)
				} else null
			Entry(stack, text, count, color)
		}
	}

	private fun layout(entries: List<Entry>): ArmorLayout.Result =
		ArmorLayout.measure(
			entries.map {
				if (it.text.isEmpty()) 0.0 else platform().font.getStringWidth(it.text).toDouble()
			},
			if (entries.any { it.text.isNotEmpty() }) platform().font.fontHeight.toDouble()
			else 0.0,
			direction.value == Direction.HORIZONTAL,
			style.value == Style.VANILLA,
			padding.value.coerceIn(0.0, 20.0).roundToInt().toDouble(),
			textPosition.value,
		)

	override fun buildContent(group: ElementGroup) {
		val entries = entries()
		if (entries.isEmpty()) return
		val layout = layout(entries)
		if (style.value == Style.CUSTOM) HudElements.addBackground(this, group)
		else
			group.addChild(
				HotbarElement(
					"hotbar",
					layout.stripX,
					layout.stripY,
					entries.size,
					direction.value != Direction.HORIZONTAL,
				)
			)
		entries.forEachIndexed { i, entry ->
			val slot = layout.slots[i]
			group.addChild(
				ItemElement(
					"item$i",
					slot.iconX,
					slot.iconY,
					entry.stack.renderHandle,
					decorations.value,
					entry.count,
				)
			)
			if (entry.text.isNotEmpty()) {
				val label =
					if (entry.color == null)
						HudElements.text(text, "info$i", entry.text, slot.textX, slot.textY)
							as DrawableElement
					else
						TextElement(
							"info$i",
							entry.text,
							slot.textX,
							slot.textY,
							1.0,
							1.0,
							entry.color,
						)
				group.addChild(label)
			}
		}
	}

	override val width: Double
		get() = layout(entries()).width

	override val height: Double
		get() = layout(entries()).height



	companion object : ModDescriptor {
		override val displayName = "Armor"
		override val description get() = "Worn armour and held item with durability."
		override val id = "ArmorDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")

		private fun countKey(stack: GameItemStack) =
			stack.registryName to if (stack.hasSubtypes) stack.metadata else 0

		internal fun interpolate(empty: Color, full: Color, percent: Int): Color {
			val fraction = percent.coerceIn(0, 100) / 100.0
			fun channel(a: Int, b: Int) = (a + (b - a) * fraction).roundToInt()
			return Color(
				channel(empty.red, full.red),
				channel(empty.green, full.green),
				channel(empty.blue, full.blue),
				channel(empty.alpha, full.alpha),
			)
		}
	}
}
