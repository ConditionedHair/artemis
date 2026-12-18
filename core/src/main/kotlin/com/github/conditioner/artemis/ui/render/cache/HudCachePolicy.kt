package com.github.conditioner.artemis.ui.render.cache

class HudCachePolicy {
	enum class Decision {
		LIVE,
		REFRESH,
		REUSE,
	}

	private val lastRefresh = LongArray(HudLayer.entries.size)
	private val lastFrame = arrayOfNulls<HudFrame>(HudLayer.entries.size)

	fun decide(
		layer: HudLayer,
		frame: HudFrame,
	): Decision {
		val slot = layer.ordinal
		if (frame.forceLive) {
			lastFrame[slot] = null
			return Decision.LIVE
		}
		val previous = lastFrame[slot]
		if (previous == null || invalidates(previous, frame) || frame.now - lastRefresh[slot] >= interval(frame)) {
			lastFrame[slot] = frame
			lastRefresh[slot] = frame.now
			return Decision.REFRESH
		}
		return Decision.REUSE
	}

	fun invalidate(layer: HudLayer) {
		lastFrame[layer.ordinal] = null
	}

	fun invalidateAll() = HudLayer.entries.forEach(::invalidate)

	private fun invalidates(
		previous: HudFrame,
		frame: HudFrame,
	): Boolean =
		previous.width != frame.width ||
			previous.height != frame.height ||
			previous.guiScale != frame.guiScale ||
			previous.inputGeneration != frame.inputGeneration ||
			previous.screenKey != frame.screenKey

	private fun interval(frame: HudFrame): Long =
		(NANOS_PER_SECOND / frame.ratePerSecond.takeIf { it.isFinite() && it > 0.0 }.let { it ?: DEFAULT_RATE }).toLong()

	private companion object {
		const val NANOS_PER_SECOND = 1e9
		const val DEFAULT_RATE = 60.0
	}
}
