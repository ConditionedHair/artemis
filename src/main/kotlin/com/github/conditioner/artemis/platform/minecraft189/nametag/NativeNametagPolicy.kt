package com.github.conditioner.artemis.platform.minecraft189.nametag

import com.github.conditioner.artemis.mod.impl.nametag.NametagStyle
import kotlin.math.roundToInt

/** Presentation gates only. Entity/team/range eligibility remains in Minecraft. */
internal object NativeNametagPolicy {
	enum class Category { PLAYER, ARMOR_STAND, OTHER }

	fun visible(style: NametagStyle?, category: Category, hiddenHud: Boolean): Boolean {
		if (style == null) return true
		if (style.hideAll) return false
		if (!hiddenHud) return true
		return when (category) {
			Category.PLAYER -> style.showPlayersWithHiddenHud
			Category.ARMOR_STAND -> style.showArmorStandsWithHiddenHud
			Category.OTHER -> style.showOthersWithHiddenHud
		}
	}

	fun selfVisible(style: NametagStyle?, thirdPerson: Boolean, inventory: Boolean): Boolean =
		style != null && !style.hideAll && if (inventory) style.showInInventory else style.showSelf && thirdPerson

	// Keep bold/italic/reset codes, but discard embedded RGB codes for an explicit override.
	fun text(value: String, customColor: Boolean): String =
		if (customColor) value.replace(Regex("(?i)§[0-9a-f]"), "§r") else value

	fun textColor(rgb: Int, alpha: Double): Int {
		// FontRenderer promotes alpha 0..3 to opaque. Callers omit a zero-alpha pass.
		val opacity = (alpha.coerceIn(0.0, 1.0) * 255.0).roundToInt().coerceIn(4, 255)
		return (rgb and 0xffffff) or (opacity shl 24)
	}
}
