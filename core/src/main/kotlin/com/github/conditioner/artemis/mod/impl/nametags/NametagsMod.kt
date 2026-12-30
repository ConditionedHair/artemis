package com.github.conditioner.artemis.mod.impl.nametags

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.Setting
import java.awt.Color

class NametagsMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Visibility")
	}

	val showSelf = settings.boolean("showSelf", true, "Show Own Nametag")
	val showInInventory = settings.boolean("showInInventory", false, "Show in Inventory")
	val hideAll = settings.boolean("hideAll", false, "Hide All Nametags")

	init {
		settings.group("Position and Text")
	}

	val scale = settings.double("scale", 1.0, "Scale", 0.25..1.0)
	val verticalOffset = settings.double("verticalOffset", 0.0, "Vertical Offset", -1.0..2.0)
	val textShadow = settings.boolean("textShadow", false, "Text Shadow")
	val customTextColor = settings.boolean("customTextColor", false, "Custom Text Color")
	val text = settings.colorStyle("text", Color.WHITE, "Text Color")

	init {
		settings.group("Background")
	}

	val background = settings.boolean("background", true, "Background")
	val backgroundStyle = settings.colorStyle("background", Color.BLACK, "Background Color", alpha = 64)
	val padding = settings.double("padding", 1.0, "Padding", 0.0..8.0)
	val cornerRadius = settings.double("cornerRadius", 0.0, "Corner Radius", 0.0..8.0)

	init {
		settings.group("Visible with F1")
	}

	val showPlayersWithHiddenHud = settings.boolean("showPlayersWithHiddenHud", false, "Players")
	val showArmorStandsWithHiddenHud = settings.boolean("showArmorStandsWithHiddenHud", false, "Armor Stands")
	val showOthersWithHiddenHud = settings.boolean("showOthersWithHiddenHud", false, "Other Entities")

	init {
		instance = this
	}

	fun style(): NametagStyle =
		NametagStyle(
			scale = scale.clamped(0.25, 1.0, 1.0),
			verticalOffset = verticalOffset.clamped(-1.0, 2.0, 0.0),
			textShadow = textShadow.value,
			customTextColor = customTextColor.value,
			textColor = text.base(),
			textAlpha = text.alpha.value.coerceIn(0, 255) / 255.0,
			background = background.value,
			backgroundColor = backgroundStyle.base(),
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

	companion object : ModDescriptor {
		override val id = "Nametags"
		override val displayName = "Nametags"
		override val description = "Show your own nametag and restyle others."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		var instance: NametagsMod? = null
			private set

		fun currentStyle(): NametagStyle? = instance?.takeIf { it.enabled.value }?.style()
	}
}
