package com.github.conditioner.artemis.mod.impl.nametag

import java.awt.Color

/** Render-time snapshot. Alpha is normalised, offsets are blocks, padding/radius are font pixels. */
data class NametagStyle(
	val scale: Double = 1.0,
	val verticalOffset: Double = 0.0,
	val textShadow: Boolean = false,
	val customTextColor: Boolean = false,
	val textColor: Color = Color.WHITE,
	val textAlpha: Double = 1.0,
	val background: Boolean = true,
	val backgroundColor: Color = Color.BLACK,
	val backgroundAlpha: Double = 0.25,
	val padding: Double = 1.0,
	val cornerRadius: Double = 0.0,
	val showSelf: Boolean = true,
	val showInInventory: Boolean = false,
	val hideAll: Boolean = false,
	val showPlayersWithHiddenHud: Boolean = false,
	val showArmorStandsWithHiddenHud: Boolean = false,
	val showOthersWithHiddenHud: Boolean = false,
)
