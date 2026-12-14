package com.github.conditioner.artemis.mod.impl.nametag

/** Presentation gates only. Entity/team/range eligibility remains in Minecraft. */
object NametagVisibility {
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

}
