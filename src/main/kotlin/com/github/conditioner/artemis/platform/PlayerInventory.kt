package com.github.conditioner.artemis.platform

interface PlayerInventory {
	/** Equipped non-empty stacks, ordered boots to helmet. Read on the game thread. */
	val armor: List<GameItemStack>

	/**
	 * Exactly four slots, boots to helmet, retaining empty slots as null. Legacy implementations
	 * fall back to padding [armor]; adapters override this to preserve actual slot identities.
	 */
	val equippedArmor: List<GameItemStack?>
		get() {
			val available = armor
			return List(4) { available.getOrNull(it) }
		}

	/** Main storage only, excluding hotbar and armor, with empty slots retained. */
	val storageSlots: List<GameItemStack?>
		get() = emptyList()

	val mainHand: GameItemStack?
		get() = null

	/**
	 * All non-empty main and armor inventory slots, each visited once. Legacy implementations can
	 * only expose the available hand and armor stacks.
	 */
	val items: List<GameItemStack>
		get() = listOfNotNull(mainHand) + armor
}
