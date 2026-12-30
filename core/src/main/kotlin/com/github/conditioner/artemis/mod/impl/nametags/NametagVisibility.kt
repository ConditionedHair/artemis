package com.github.conditioner.artemis.mod.impl.nametags

object NametagVisibility {
	enum class Category { PLAYER, ARMOR_STAND, OTHER }

	private var inventoryDepth = 0

	fun visible(category: Category, hiddenHud: Boolean, style: NametagStyle? = NametagsMod.currentStyle()): Boolean {
		if (style == null) return true
		if (style.hideAll) return false
		if (!hiddenHud) return true
		return when (category) {
			Category.PLAYER -> style.showPlayersWithHiddenHud
			Category.ARMOR_STAND -> style.showArmorStandsWithHiddenHud
			Category.OTHER -> style.showOthersWithHiddenHud
		}
	}

	fun guiEnabled(
		vanilla: Boolean,
		category: Category,
		hiddenHud: Boolean,
		style: NametagStyle? = NametagsMod.currentStyle(),
	): Boolean = if (style == null) vanilla else visible(category, hiddenHud, style)

	fun hidesAsCamera(
		entity: Any,
		camera: Any?,
		player: Any?,
		thirdPerson: Boolean,
		style: () -> NametagStyle? = NametagsMod::currentStyle,
	): Boolean = entity === camera && (entity !== player || !selfVisible(style(), thirdPerson))

	fun <T> inInventory(action: () -> T): T {
		inventoryDepth++
		try {
			return action()
		} finally {
			inventoryDepth--
		}
	}

	private fun selfVisible(style: NametagStyle?, thirdPerson: Boolean): Boolean =
		style != null && !style.hideAll &&
			if (inventoryDepth > 0) style.showInInventory else style.showSelf && thirdPerson
}
