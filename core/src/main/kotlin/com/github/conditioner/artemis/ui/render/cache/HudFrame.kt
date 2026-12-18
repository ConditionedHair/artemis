package com.github.conditioner.artemis.ui.render.cache

data class HudFrame(
	val now: Long,
	val width: Int,
	val height: Int,
	val guiScale: Int,
	val inputGeneration: Long,
	val screenKey: Int,
	val forceLive: Boolean,
	val ratePerSecond: Double,
)
