package com.github.conditioner.artemis.mod.impl.clickrate

internal data class ClickRateOptions(
	val button: Int,
	val divider: String,
	val hideAfter: Double,
)

internal data class ClickRateDisplay(val text: String, val visible: Boolean)

/** Monotonic inactivity policy and a 100 ms text refresh, independent of native input. */
internal class ClickRatePresentation {
	private var previous: ClickRateOptions? = null
	private var refreshed: Long? = null
	private var activated = 0L
	private var text = "0 | 0"

	fun update(
		now: Long,
		left: Int,
		right: Int,
		lastLeft: Long?,
		lastRight: Long?,
		options: ClickRateOptions,
	): ClickRateDisplay {
		if (previous == null || previous?.hideAfter != options.hideAfter) activated = now
		val lastRefresh = refreshed
		if (previous != options || lastRefresh == null || now - lastRefresh >= 100_000_000L) {
			text = text(left, right, options)
			refreshed = now
		}
		previous = options
		var idle = now - activated
		if (options.button != 1 && lastLeft != null) idle = minOf(idle, now - lastLeft)
		if (options.button != 0 && lastRight != null) idle = minOf(idle, now - lastRight)
		return ClickRateDisplay(text, options.hideAfter <= 0.0 || idle <= options.hideAfter * 1_000_000_000.0)
	}

	companion object {
		fun text(left: Int, right: Int, options: ClickRateOptions): String =
			when (options.button) {
				0 -> left.toString()
				1 -> right.toString()
				else -> "$left${options.divider}$right"
			}
	}
}
