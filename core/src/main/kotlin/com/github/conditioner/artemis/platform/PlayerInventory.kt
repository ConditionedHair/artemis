package com.github.conditioner.artemis.platform

interface PlayerInventory {
	val armor: List<GameItemStack>

	val equippedArmor: List<GameItemStack?>
		get() {
			val available = armor
			return List(4) { available.getOrNull(it) }
		}

	val storageSlots: List<GameItemStack?>
		get() = emptyList()

	val mainHand: GameItemStack?
		get() = null

	val items: List<GameItemStack>
		get() = listOfNotNull(mainHand) + armor
}
