package com.github.conditioner.artemis.mod.impl.nametag

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

/** Independent native nametag customisation, with no Fabric or OneConfig dependency. */
class NametagsMod : ConfigurableMod(), ModDescriptor by Companion {
	val scale = settings.double("scale", 1.0)
	val verticalOffset = settings.double("verticalOffset", 0.0)
	val textShadow = settings.boolean("textShadow", false)
	val customTextColor = settings.boolean("customTextColor", false)
	val text = settings.colorStyle("text", Color.WHITE)
	val background = settings.boolean("background", true)
	val backgroundStyle = settings.colorStyle("background", Color.BLACK, alpha = 64)
	val padding = settings.double("padding", 1.0)
	val cornerRadius = settings.double("cornerRadius", 0.0)
	val showSelf = settings.boolean("showSelf", true)
	val showInInventory = settings.boolean("showInInventory", false)
	val hideAll = settings.boolean("hideAll", false)
	val showPlayersWithHiddenHud = settings.boolean("showPlayersWithHiddenHud", false)
	val showArmorStandsWithHiddenHud = settings.boolean("showArmorStandsWithHiddenHud", false)
	val showOthersWithHiddenHud = settings.boolean("showOthersWithHiddenHud", false)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsHeading("Visibility"),
			SettingsGroup(
				8.0,
				BooleanSettingControl("Show Own Nametag", showSelf),
				BooleanSettingControl("Show in Inventory", showInInventory),
				BooleanSettingControl("Hide All Nametags", hideAll),
			),
			SettingsHeading("Position and Text"),
			SettingsGroup(
				8.0,
				SliderSettingControl("Scale", scale, 0.25, 1.0),
				SliderSettingControl("Vertical Offset", verticalOffset, -1.0, 2.0),
				BooleanSettingControl("Text Shadow", textShadow),
				BooleanSettingControl("Custom Text Color", customTextColor),
				ColorSettingControl("Text Color", text),
			),
			SettingsHeading("Background"),
			SettingsGroup(
				8.0,
				BooleanSettingControl("Background", background),
				ColorSettingControl("Background Color", backgroundStyle),
				SliderSettingControl("Padding", padding, 0.0, 8.0),
				SliderSettingControl("Corner Radius", cornerRadius, 0.0, 8.0),
			),
			SettingsHeading("Visible with F1"),
			SettingsGroup(
				8.0,
				BooleanSettingControl("Players", showPlayersWithHiddenHud),
				BooleanSettingControl("Armor Stands", showArmorStandsWithHiddenHud),
				BooleanSettingControl("Other Entities", showOthersWithHiddenHud),
			),
		)

	init {
		instance = this
	}

	/** Clamps persisted settings at the rendering boundary, including finite out-of-range values. */
	fun style(): NametagStyle =
		NametagStyle(
			scale = scale.clamped(0.25, 1.0, 1.0),
			verticalOffset = verticalOffset.clamped(-1.0, 2.0, 0.0),
			textShadow = textShadow.value,
			customTextColor = customTextColor.value,
			textColor = opaque(text),
			textAlpha = text.alpha.value.coerceIn(0, 255) / 255.0,
			background = background.value,
			backgroundColor = opaque(backgroundStyle),
			backgroundAlpha = backgroundStyle.alpha.value.coerceIn(0, 255) / 255.0,
			padding = padding.clamped(0.0, 8.0, 1.0),
			cornerRadius = cornerRadius.clamped(0.0, 8.0, 0.0),
			showSelf = showSelf.value,
			showInInventory = showInInventory.value,
			hideAll = hideAll.value,
			showPlayersWithHiddenHud = showPlayersWithHiddenHud.value,
			showArmorStandsWithHiddenHud = showArmorStandsWithHiddenHud.value,
			showOthersWithHiddenHud = showOthersWithHiddenHud.value,
		)

	private fun Setting<Double>.clamped(min: Double, max: Double, fallback: Double): Double =
		value.let { if (it.isFinite()) it.coerceIn(min, max) else fallback }

	/** Opacity is reported separately, so the colour itself is opaque. */
	private fun opaque(style: ColorStyle): Color =
		if (style.chroma.value)
			Color(Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.8f, 0.8f))
		else style.color.value

	companion object : ModDescriptor {
		override val displayName = "Nametags"
		override val description get() = "Show your own nametag and restyle others."
		override val category get() = ModCategory.VISUAL
		override val id = "Nametags"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		var instance: NametagsMod? = null
			private set

		@JvmStatic
		fun currentStyle(): NametagStyle? = instance?.takeIf { it.enabled.value }?.style()
	}
}
