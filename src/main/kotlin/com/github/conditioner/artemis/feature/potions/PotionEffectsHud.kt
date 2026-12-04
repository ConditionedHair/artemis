package com.github.conditioner.artemis.feature.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

/** EvergreenHUD-inspired core controls using Artemis's own renderer and settings. */
open class PotionEffectsHud
internal constructor(
    private val active: () -> List<PotionEntry>,
    private val dummy: () -> List<PotionEntry>,
    private val font: () -> FontRenderer,
) : HudMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    constructor() :
        this(
            PotionEffectAccess::activeEffects,
            PotionEffectAccess::dummyEffects,
            { ArtemisClient.platform.font },
        )

    private fun checked(key: String) = settings.getInt(key) == 1

    private fun formatting(prefix: String) = buildString {
        if (checked(prefix + "bold")) append("§l")
        if (checked(prefix + "italic")) append("§o")
        if (checked(prefix + "underline")) append("§n")
    }

    internal fun options() =
        PotionLayout.Options(
            mode = settings.getInt("layout"),
            horizontal = settings.getInt("direction") == 1,
            alignment = settings.getInt("alignment"),
            spacing = settings.getDouble("spacing").coerceIn(0.0, 10.0),
            iconSpacing = settings.getDouble("iconspacing").coerceIn(0.0, 10.0),
            sorting = settings.getInt("sorting"),
            reversed = checked("reversed"),
            icon = checked("showicon"),
            name = checked("showname"),
            duration = checked("showduration"),
            amplifier = checked("showamplifier"),
            arabic = settings.getInt("amplifierstyle") == 1,
            customName = settings["customname"] as String,
            case = settings.getInt("namecase"),
            nameFormatting = formatting("name"),
            durationFormatting = formatting("duration"),
            beneficial = checked("beneficial"),
            harmful = checked("harmful"),
            ambient = checked("ambient"),
            nonambient = checked("nonambient"),
            finite = checked("finite"),
            permanent = checked("permanent"),
        )

    private fun layout(): PotionLayout.Layout {
        val entries = PotionLayout.select(active(), showPreview, dummy)
        val font = font()
        return PotionLayout.layout(entries, options(), font.fontHeight.toDouble()) {
            font.getStringWidth(it).toDouble()
        }
    }

    override fun buildContent(group: ElementGroup) {
        val layout = layout()
        if (layout.rows.isEmpty()) return
        HudElements.addBackground(this, group)
        val now = System.currentTimeMillis()
        for ((index, row) in layout.rows.withIndex()) {
            val hidden =
                PotionLayout.blinkHidden(
                    row.effect,
                    settings.getDouble("blinkthreshold"),
                    now,
                    showPreview,
                )
            if (row.icon != null && !(hidden && checked("blinkicon"))) {
                PotionEffectAccess.drawStatusIcon(
                    group,
                    row.icon.icon!!,
                    row.icon.x,
                    row.icon.y,
                    "icon$index",
                )
            }
            fun text(part: PotionLayout.Part?, style: String) {
                if (part != null && !(hidden && checked("blink$style"))) {
                    group.addChild(
                        HudElements.text(settings, "$style$index", part.text, part.x, part.y, style)
                            as DrawableElement
                    )
                }
            }
            text(row.name, "name")
            text(row.duration, "duration")
        }
    }

    override val width: Double
        get() = layout().width

    override val height: Double
        get() = layout().height

    override val displayName = "Potions"
    override val id = "PotionDisplay"
    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        internal fun createDefaultSettings(): Map<String, Any> = buildMap {
            for (prefix in listOf("background", "name", "duration")) {
                put(prefix + "color", if (prefix == "background") Color.BLACK else Color.WHITE)
                put(prefix + "chroma", false)
                put(prefix + "alpha", if (prefix == "background") 50 else 255)
            }
            for (key in
                listOf(
                    "showicon",
                    "showname",
                    "showduration",
                    "showamplifier",
                    "beneficial",
                    "harmful",
                    "ambient",
                    "nonambient",
                    "finite",
                    "permanent",
                )) put(key, 1)
            for (key in
                listOf(
                    "layout",
                    "direction",
                    "alignment",
                    "sorting",
                    "reversed",
                    "amplifierstyle",
                    "namecase",
                    "blinkicon",
                    "blinkname",
                    "blinkduration",
                    "namebold",
                    "nameitalic",
                    "nameunderline",
                    "durationbold",
                    "durationitalic",
                    "durationunderline",
                )) put(key, 0)
            put("spacing", 5.0)
            put("iconspacing", 2.0)
            put("blinkthreshold", 10.0)
            put("customname", "#effect")
        }

        private fun choice(label: String, key: String, vararg modes: String) =
            ChoiceSettingControl(label, 20.0, key, *modes)

        private fun toggle(label: String, key: String) = BooleanSettingControl(label, key)

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    choice("Layout", "layout", "Full", "Single Line", "Stacked"),
                    choice("List Direction", "direction", "Vertical", "Horizontal"),
                    choice("Text Alignment", "alignment", "Left", "Center", "Right"),
                    SliderSettingControl("Effect Spacing", "spacing", 0.0, 10.0),
                    SliderSettingControl("Icon Spacing", "iconspacing", 0.0, 10.0),
                    choice(
                        "Sorting",
                        "sorting",
                        "Native",
                        "Name",
                        "Duration",
                        "Amplifier",
                        "Beneficial First",
                        "Nonambient First",
                    ),
                    toggle("Reverse Order", "reversed"),
                ),
                SettingsGroup(
                    8.0,
                    toggle("Show Icon", "showicon"),
                    toggle("Show Name", "showname"),
                    toggle("Show Duration", "showduration"),
                    toggle("Show Amplifier", "showamplifier"),
                    choice("Amplifier Style", "amplifierstyle", "Roman", "Arabic"),
                    TextSettingControl("Custom Name (#effect)", "customname"),
                    choice("Name Case", "namecase", "Original", "UPPER", "lower"),
                    toggle("Bold Name", "namebold"),
                    toggle("Italic Name", "nameitalic"),
                    toggle("Underline Name", "nameunderline"),
                    toggle("Bold Duration", "durationbold"),
                    toggle("Italic Duration", "durationitalic"),
                    toggle("Underline Duration", "durationunderline"),
                ),
                SettingsGroup(
                    8.0,
                    toggle("Blink Icon", "blinkicon"),
                    toggle("Blink Name", "blinkname"),
                    toggle("Blink Duration", "blinkduration"),
                    SliderSettingControl("Blink Threshold (s)", "blinkthreshold", 0.0, 60.0),
                ),
                SettingsGroup(
                    8.0,
                    toggle("Show Beneficial Effects", "beneficial"),
                    toggle("Show Harmful Effects", "harmful"),
                    toggle("Show Ambient Effects", "ambient"),
                    toggle("Show Nonambient Effects", "nonambient"),
                    toggle("Show Finite Effects", "finite"),
                    toggle("Show Permanent Effects", "permanent"),
                ),
                SettingsGroup(
                    8.0,
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("Name Color", "namecolor", "namealpha", "namechroma"),
                    ColorSettingControl(
                        "Duration Color",
                        "durationcolor",
                        "durationalpha",
                        "durationchroma",
                    ),
                ),
            )
    }
}
