package com.github.conditioner.artemis.mod.impl.legacyanimations

class SneakCamera {
	private var previousDrop = 0F
	private var drop = 0F

	fun tick(sneaking: Boolean, speed: Float) {
		previousDrop = drop
		val rate = if (sneaking) LOWERING_RATE else RISING_RATE
		drop += (dropWhen(sneaking) - drop) * (rate * speed).coerceAtMost(1F)
	}

	fun eyeHeight(vanilla: Float, sneaking: Boolean, partialTicks: Float): Float =
		vanilla + dropWhen(sneaking) - (previousDrop + (drop - previousDrop) * partialTicks)

	private fun dropWhen(sneaking: Boolean) = if (sneaking) SNEAK_DROP else 0F

	private companion object {
		const val SNEAK_DROP = 0.08F
		const val LOWERING_RATE = 1F
		const val RISING_RATE = 0.6F
	}
}
