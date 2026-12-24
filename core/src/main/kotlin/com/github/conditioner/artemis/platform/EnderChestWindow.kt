package com.github.conditioner.artemis.platform

class EnderChestWindow(
	val identity: Any,
	val size: Int,
	val actualEnderInventory: Boolean,
	val matchesEnderTitle: Boolean,
	val slots: () -> List<GameItemStack?>,
)
