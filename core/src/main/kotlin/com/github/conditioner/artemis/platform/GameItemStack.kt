package com.github.conditioner.artemis.platform

interface GameItemStack {
	val renderHandle: Any
	val durability: Int
	val maxDurability: Int

	val registryName: String
		get() = ""

	val displayName: String
		get() = registryName

	val count: Int
		get() = 1

	val metadata: Int
		get() = 0

	val hasSubtypes: Boolean
		get() = false

	val durabilityFraction: Double
		get() =
			if (maxDurability <= 0) 1.0
			else (durability.toDouble() / maxDurability).coerceIn(0.0, 1.0)
}
