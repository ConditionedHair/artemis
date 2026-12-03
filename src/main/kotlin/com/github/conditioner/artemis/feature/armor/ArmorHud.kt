package com.github.conditioner.artemis.feature.armor

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.mod.ScreenPosition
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
    HudMod(defaults(), sections()), ModDescriptor {
    // Missing schema is filled with zero by the settings store. Reset once, then persist version 1.
    override var settings: ModSettings
        get() = super.settings
        set(value) {
            super.settings =
                if (value.asMap()["armorschema"] == 1) value
                else
                    ModSettings(
                        defaults() + mapOf("armorschema" to 1, "enabled" to false, "scale" to 1.0)
                    )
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
        val enabled = slotKeys.map { settings.getInt(it) == 1 }
        var selected = slots.mapIndexedNotNull { i, stack ->
            if (enabled[i] && stack != null) stack to (i == 4) else null
        }
        val preview = showPreview && selected.isEmpty()
        if (preview)
            selected = examples.mapIndexedNotNull { i, stack ->
                if (enabled[i]) stack to (i == 4) else null
            }
        if (settings.getInt("reversed") == 1) selected = selected.reversed()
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
            val mode = settings.getInt("extrainfo")
            val text =
                when (mode) {
                    1 -> if (stack.maxDurability > 0) stack.durability.toString() else ""
                    2 -> if (stack.maxDurability > 0) "$percent%" else ""
                    3 -> stack.displayName
                    4 -> carried(stack).toString()
                    else -> ""
                }
            val count =
                when {
                    settings.getInt("arrowcount") == 1 && stack.registryName == "minecraft:bow" ->
                        arrows.toString()
                    settings.getInt("heldcount") == 1 && held ->
                        carried(stack).takeIf { it > 1 }?.toString()
                    else -> null
                }
            val color =
                if (
                    settings.getInt("dynamiccolor") == 1 && stack.maxDurability > 0 && mode in 1..2
                ) {
                    interpolate(endpointColor("empty"), endpointColor("full"), percent)
                } else null
            Entry(stack, text, count, color)
        }
    }

    private fun endpointColor(prefix: String): Color =
        if (settings.getBoolean(prefix + "chroma"))
            HudElements.chroma(0.0, 0.0, settings.getInt(prefix + "alpha"), 4000)
        else
            HudElements.withAlpha(
                settings.get(prefix + "color", Color::class.java),
                settings.getInt(prefix + "alpha"),
            )

    private fun layout(entries: List<Entry>): ArmorLayout.Result =
        ArmorLayout.measure(
            entries.map {
                if (it.text.isEmpty()) 0.0 else platform().font.getStringWidth(it.text).toDouble()
            },
            if (entries.any { it.text.isNotEmpty() }) platform().font.fontHeight.toDouble()
            else 0.0,
            settings.getInt("direction") == 0,
            settings.getInt("style") == 1,
            settings.getDouble("padding").coerceIn(0.0, 20.0).roundToInt().toDouble(),
            settings.getInt("textposition").coerceIn(0, 3),
        )

    override fun buildContent(group: ElementGroup) {
        val entries = entries()
        if (entries.isEmpty()) return
        val layout = layout(entries)
        if (settings.getInt("style") == 0) HudElements.addBackground(this, group)
        else
            group.addChild(
                HotbarElement(
                    "hotbar",
                    layout.stripX,
                    layout.stripY,
                    entries.size,
                    settings.getInt("direction") != 0,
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
                    settings.getInt("decorations") == 1,
                    entry.count,
                )
            )
            if (entry.text.isNotEmpty()) {
                val label =
                    if (entry.color == null)
                        HudElements.text(
                            settings,
                            "info$i",
                            entry.text,
                            slot.textX,
                            slot.textY,
                            "text",
                        ) as DrawableElement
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

    override val displayName = "Armor"
    override val id = "ArmorDisplay"
    override val supportedVersions
        get() = arrayOf("1.8.9")

    companion object {
        private val slotKeys = listOf("helmet", "chestplate", "leggings", "boots", "mainhand")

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

        private fun defaults(): Map<String, Any> =
            mapOf(
                "armorschema" to 0,
                "position" to ScreenPosition(0.71, 1.0, ScreenPosition.Anchor.BOTTOM_LEFT),
                "style" to 0,
                "padding" to 5.0,
                "direction" to 0,
                "reversed" to 0,
                "helmet" to 1,
                "chestplate" to 1,
                "leggings" to 1,
                "boots" to 1,
                "mainhand" to 1,
                "decorations" to 1,
                "arrowcount" to 1,
                "heldcount" to 0,
                "extrainfo" to 0,
                "textposition" to 1,
                "dynamiccolor" to 0,
                "fullcolor" to Color.WHITE,
                "fullalpha" to 255,
                "fullchroma" to false,
                "emptycolor" to Color(255, 85, 85),
                "emptyalpha" to 255,
                "emptychroma" to false,
                "textcolor" to Color.WHITE,
                "textalpha" to 255,
                "textchroma" to false,
                "backgroundcolor" to Color.BLACK,
                "backgroundalpha" to 50,
                "backgroundchroma" to false,
            )

        private fun sections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    ChoiceSettingControl("Style", 15.0, "style", "Custom", "Vanilla"),
                    BooleanSettingControl("Helmet", "helmet"),
                    BooleanSettingControl("Chestplate", "chestplate"),
                    BooleanSettingControl("Leggings", "leggings"),
                    BooleanSettingControl("Boots", "boots"),
                    BooleanSettingControl("Main Hand", "mainhand"),
                    ConditionalSettingControl(
                        SliderSettingControl("Padding", "padding", 0.0, 20.0),
                        "style",
                        0,
                    ),
                    ChoiceSettingControl("Direction", 15.0, "direction", "Horizontal", "Vertical"),
                    BooleanSettingControl("Reversed", "reversed"),
                    BooleanSettingControl("Item Decorations", "decorations"),
                    BooleanSettingControl("Bow Arrow Count", "arrowcount"),
                    BooleanSettingControl("Held Item Count", "heldcount"),
                    ChoiceSettingControl(
                        "Extra Info",
                        15.0,
                        "extrainfo",
                        "None",
                        "Durability",
                        "Durability %",
                        "Item Name",
                        "Item Count",
                    ),
                    ChoiceSettingControl(
                        "Text Position",
                        15.0,
                        "textposition",
                        "Left",
                        "Right",
                        "Above",
                        "Below",
                    ),
                    BooleanSettingControl("Dynamic Durability Color", "dynamiccolor"),
                    ConditionalSettingControl(
                        ColorSettingControl(
                            "Full Durability Color",
                            "fullcolor",
                            "fullalpha",
                            "fullchroma",
                        ),
                        "dynamiccolor",
                        1,
                    ),
                    ConditionalSettingControl(
                        ColorSettingControl(
                            "Empty Durability Color",
                            "emptycolor",
                            "emptyalpha",
                            "emptychroma",
                        ),
                        "dynamiccolor",
                        1,
                    ),
                    ColorSettingControl("Text Color", "textcolor", "textalpha", "textchroma"),
                    ConditionalSettingControl(
                        ColorSettingControl(
                            "Background Color",
                            "backgroundcolor",
                            "backgroundalpha",
                            "backgroundchroma",
                        ),
                        "style",
                        0,
                    ),
                )
            )
    }
}
