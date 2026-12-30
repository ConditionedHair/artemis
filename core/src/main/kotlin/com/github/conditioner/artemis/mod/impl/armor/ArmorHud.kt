package com.github.conditioner.artemis.mod.impl.armor

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.mod.settings.SettingValues
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.roundToInt

class ArmorHud(private val platform: () -> GamePlatform = { ArtemisClient.platform }) :
	MeasuredHud({ ScreenPosition(1.0 - ScreenPosition.INSET_X, 1.0 - ScreenPosition.INSET_Y, ScreenPosition.Anchor.BOTTOM_RIGHT) }),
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

	enum class TextPosition(override val label: String, internal val beforeIcon: Boolean, internal val stacked: Boolean) :
		Labeled {
		LEFT("Left", beforeIcon = true, stacked = false),
		RIGHT("Right", beforeIcon = false, stacked = false),
		ABOVE("Above", beforeIcon = true, stacked = true),
		BELOW("Below", beforeIcon = false, stacked = true),
	}

	val armorSchema = settings.int("armorSchema", 0)
	val style = settings.choice("style", Style.CUSTOM, "Style")
	val slotShown =
		listOf(
			settings.booleanAsInt("helmet", true, "Helmet"),
			settings.booleanAsInt("chestplate", true, "Chestplate"),
			settings.booleanAsInt("leggings", true, "Leggings"),
			settings.booleanAsInt("boots", true, "Boots"),
			settings.booleanAsInt("mainHand", true, "Main Hand"),
		)
	val padding = settings.double("padding", 3.0, "Item Spacing", 0.0..20.0) { style.value == Style.CUSTOM }
	val direction = settings.choice("direction", Direction.VERTICAL, "Direction")
	val reversed = settings.booleanAsInt("reversed", false, "Reversed")
	val decorations = settings.booleanAsInt("decorations", true, "Item Decorations")
	val arrowCount = settings.booleanAsInt("arrowCount", true, "Bow Arrow Count")
	val heldCount = settings.booleanAsInt("heldCount", false, "Held Item Count")
	val extraInfo = settings.choice("extraInfo", ExtraInfo.DURABILITY, "Extra Info")
	val durabilityLine = settings.boolean("durabilityLine", true, "Durability Line") { style.value == Style.CUSTOM }
	val textPosition = settings.choice("textPosition", TextPosition.LEFT, "Text Position")
	val dynamicColor = settings.booleanAsInt("dynamicColor", false, "Dynamic Durability Color")
	val fullDurability = settings.colorStyle("full", colorScheme.white, "Full Durability Color") { dynamicColor.value }
	val emptyDurability =
		settings.colorStyle("empty", colorScheme.danger, "Empty Durability Color") { dynamicColor.value }
	val text = settings.colorStyle("text", colorScheme.white, "Text Color")
	val worn = settings.colorStyle("worn", colorScheme.danger, "Nearly Broken Color") { !dynamicColor.value }

	override val look
		get() = super.look + listOf(style, padding, direction, extraInfo, durabilityLine, textPosition, dynamicColor)

	override val formerPosition get() = ScreenPosition(0.71, 1.0, ScreenPosition.Anchor.BOTTOM_LEFT)

	init {
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0) { style.value == Style.CUSTOM }
		settings.show(background, "Background Color") { style.value == Style.CUSTOM }
	}

	init {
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

	private class Entry(
		val stack: GameItemStack,
		val text: String,
		val count: String?,
		val color: Color?,
		val wear: Double?,
	)

	private val lined get() = durabilityLine.value && style.value == Style.CUSTOM

	private fun entries(): List<Entry> {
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
				} else if (stack.maxDurability > 0 && percent < WORN_PERCENT) worn.resolve()
				else null
			val wear = stack.durabilityFraction.takeIf { stack.maxDurability > 0 && lined }
			Entry(stack, text, count, color, wear)
		}
	}

	private fun layout(entries: List<Entry>): ArmorLayout.Result {
		val font = platform().font
		val labels = entries.map { if (it.text.isEmpty()) 0.0 else font.stringWidth(it.text) }
		val textHeight = font.fontHeight.toDouble()
		val horizontal = direction.value == Direction.HORIZONTAL
		return when (style.value) {
			Style.VANILLA -> ArmorLayout.hotbar(labels, textHeight, horizontal, textPosition.value)
			Style.CUSTOM -> {
				val gap = padding.value.coerceIn(0.0, 20.0).roundToInt().toDouble()
				val infoWidths = entries.zip(labels) { entry, label -> if (entry.wear == null) label else maxOf(label, LINE_WIDTH) }
				val infoHeight =
					(if (labels.any { it > 0.0 }) textHeight else 0.0) + if (entries.any { it.wear != null }) LINE_DROP + LINE_THICKNESS else 0.0
				ArmorLayout.plates(infoWidths, infoHeight, horizontal, gap, textPosition.value)
			}
		}
	}

	override fun measure(): HudLayout {
		val entries = entries()
		if (entries.isEmpty()) return HudLayout.EMPTY
		val layout = layout(entries)
		return HudLayout(layout.width, layout.height) {
			if (style.value == Style.CUSTOM) layout.plates.forEach { drawPlate(it) }
			else hotbar(layout.stripX, layout.stripY, entries.size, direction.value == Direction.VERTICAL)
			entries.zip(layout.slots).forEach { (entry, slot) -> drawEntry(entry, slot) }
		}
	}

	private fun Canvas.drawEntry(entry: Entry, slot: ArmorLayout.Placement) {
		val decorated = decorations.value && (entry.wear == null || entry.count != null)
		item(entry.stack.renderHandle, slot.iconX, slot.iconY, decorated, entry.count)
		if (entry.wear != null) drawWear(entry.wear, entry.color, slot, below = entry.text.isNotEmpty())
		if (entry.text.isEmpty()) return
		if (entry.color == null) text(entry.text, slot.textX, slot.textY, text)
		else text(entry.text, slot.textX, slot.textY, entry.color)
	}

	private fun Canvas.drawPlate(plate: ArmorLayout.Plate) {
		val position = position.value
		val color = background.resolve(position.absoluteX(this@ArmorHud) + plate.x, position.absoluteY(this@ArmorHud) + plate.y)
		val radius = backgroundRadius.value.coerceIn(0.0, minOf(plate.width, plate.height) / 2)
		rectangle(plate.x, plate.y, plate.width, plate.height, color, radius)
	}

	private fun Canvas.drawWear(fraction: Double, color: Color?, slot: ArmorLayout.Placement, below: Boolean) {
		val fill = color ?: text.resolve()
		val y = slot.textY + if (below) textHeight + LINE_DROP else 0.0
		rectangle(slot.textX, y, LINE_WIDTH, LINE_THICKNESS, text.resolve().faded(TRACK_OPACITY))
		rectangle(slot.textX, y, LINE_WIDTH * fraction.coerceIn(0.0, 1.0), LINE_THICKNESS, fill)
	}

	companion object : ModDescriptor {
		private const val WORN_PERCENT = 15
		private const val LINE_WIDTH = 17.5
		private const val LINE_THICKNESS = 0.8
		private const val LINE_DROP = 1.0
		private const val TRACK_OPACITY = 0.28

		override val id = "Armor"
		override val previousIds = listOf("ArmorDisplay")
		override val displayName = "Armor"
		override val description = "Worn armor and held item with durability."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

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
