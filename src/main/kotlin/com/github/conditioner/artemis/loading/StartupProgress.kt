package com.github.conditioner.artemis.loading

/** Milestone progress, not a prediction of remaining loading time. */
internal class StartupProgress(private val startedAt: Long) {
	private var transitionAt = startedAt
	private var transitionFrom = .06

	var stage: Int = 0
		private set

	var complete: Boolean = false
		private set

	val fraction: Double
		get() = if (complete) 1.0 else fractions[stage]

	val label: String
		get() = if (complete) "Ready when you are" else labels[stage]

	fun advance(next: Int, now: Long) {
		require(next in labels.indices) { "Unknown startup milestone: $next" }
		if (next <= stage) return
		transitionFrom = displayedFraction(now)
		transitionAt = now
		stage = next
	}

	/** One shared eased value drives the ring, dot, line and percentage. */
	fun displayedFraction(now: Long, reducedMotion: Boolean = false): Double {
		if (complete || reducedMotion) return fraction
		val t = ((now - transitionAt) / 250_000_000.0).coerceIn(0.0, 1.0)
		val eased = t * t * (3 - 2 * t)
		return transitionFrom + (fraction - transitionFrom) * eased
	}

	fun finish() {
		complete = true
	}

	fun elapsedSeconds(now: Long): Double = (now - startedAt).coerceAtLeast(0) / 1_000_000_000.0

	private companion object {
		val fractions = doubleArrayOf(.06, .14, .43, .69, .88)
		val labels =
			arrayOf(
				"Starting Artemis",
				"Loading resources",
				"Preparing textures",
				"Building your interface",
				"Finishing up",
			)
	}
}
