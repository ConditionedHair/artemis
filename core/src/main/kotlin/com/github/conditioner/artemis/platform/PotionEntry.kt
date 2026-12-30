package com.github.conditioner.artemis.platform

data class PotionEntry(
	val id: Int,
	val name: String,
	val ticks: Int,
	val amplifier: Int = 0,
	val icon: Int? = null,
	val harmful: Boolean = false,
	val ambient: Boolean = false,
	val permanent: Boolean = false,
) {
	fun endsWithin(limit: Int): Boolean = !permanent && ticks < limit
}
