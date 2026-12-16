package com.github.conditioner.artemis.mod.impl.nametag

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import java.awt.Color

/** Independent native nametag customisation, with no Fabric or OneConfig dependency. */
class NametagsMod : ConfigurableMod(
	mapOf(
		"scale" to 1.0, "verticalOffset" to 0.0,
		"textShadow" to false, "customTextColor" to false,
		"textColor" to Color.WHITE, "textAlpha" to 255, "textChroma" to false,
		"background" to true, "backgroundColor" to Color.BLACK,
		"backgroundAlpha" to 64, "backgroundChroma" to false,
		"padding" to 1.0, "cornerRadius" to 0.0,
		"showSelf" to true, "showInInventory" to false, "hideAll" to false,
		"showPlayersWithHiddenHud" to false,
		"showArmorStandsWithHiddenHud" to false,
		"showOthersWithHiddenHud" to false,
	),
	listOf(
		SettingsHeading("Visibility"),
		SettingsGroup(8.0,
			BooleanSettingControl("Show Own Nametag", "showSelf"),
			BooleanSettingControl("Show in Inventory", "showInInventory"),
			BooleanSettingControl("Hide All Nametags", "hideAll"),
		),
		SettingsHeading("Position and Text"),
		SettingsGroup(8.0,
			SliderSettingControl("Scale", "scale", 0.25, 1.0),
			SliderSettingControl("Vertical Offset", "verticalOffset", -1.0, 2.0),
			BooleanSettingControl("Text Shadow", "textShadow"),
			BooleanSettingControl("Custom Text Color", "customTextColor"),
			ColorSettingControl("Text Color", "textColor", "textAlpha", "textChroma"),
		),
		SettingsHeading("Background"),
		SettingsGroup(8.0,
			BooleanSettingControl("Background", "background"),
			ColorSettingControl("Background Color", "backgroundColor", "backgroundAlpha", "backgroundChroma"),
			SliderSettingControl("Padding", "padding", 0.0, 8.0),
			SliderSettingControl("Corner Radius", "cornerRadius", 0.0, 8.0),
		),
		SettingsHeading("Visible with F1"),
		SettingsGroup(8.0,
			BooleanSettingControl("Players", "showPlayersWithHiddenHud"),
			BooleanSettingControl("Armor Stands", "showArmorStandsWithHiddenHud"),
			BooleanSettingControl("Other Entities", "showOthersWithHiddenHud"),
		),
	),
), ModDescriptor by Companion {
	init { instance = this }



	/** Clamps persisted settings at the rendering boundary, including finite out-of-range values. */
	fun style(): NametagStyle = NametagStyle(
		scale = number("scale", 0.25, 1.0, 1.0),
		verticalOffset = number("verticalOffset", -1.0, 2.0, 0.0),
		textShadow = settings.getBoolean("textShadow"),
		customTextColor = settings.getBoolean("customTextColor"),
		textColor = color("text"),
		textAlpha = settings.getInt("textAlpha").coerceIn(0, 255) / 255.0,
		background = settings.getBoolean("background"),
		backgroundColor = color("background"),
		backgroundAlpha = settings.getInt("backgroundAlpha").coerceIn(0, 255) / 255.0,
		padding = number("padding", 0.0, 8.0, 1.0),
		cornerRadius = number("cornerRadius", 0.0, 8.0, 0.0),
		showSelf = settings.getBoolean("showSelf"),
		showInInventory = settings.getBoolean("showInInventory"),
		hideAll = settings.getBoolean("hideAll"),
		showPlayersWithHiddenHud = settings.getBoolean("showPlayersWithHiddenHud"),
		showArmorStandsWithHiddenHud = settings.getBoolean("showArmorStandsWithHiddenHud"),
		showOthersWithHiddenHud = settings.getBoolean("showOthersWithHiddenHud"),
	)

	private fun number(key: String, min: Double, max: Double, fallback: Double): Double =
		settings.getDouble(key).let { if (it.isFinite()) it.coerceIn(min, max) else fallback }

	private fun color(prefix: String): Color =
		if (settings.getBoolean(prefix + "Chroma"))
			Color(Color.HSBtoRGB((System.currentTimeMillis() % 4000) / 4000f, 0.8f, 0.8f))
		else settings.get(prefix + "Color", Color::class.java)

	companion object : ModDescriptor {
		override val displayName = "Nametags"
		override val id = "Nametags"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		var instance: NametagsMod? = null
			private set

		@JvmStatic
		fun currentStyle(): NametagStyle? = instance?.takeIf { it.settings.getBoolean("enabled") }?.style()
	}
}
