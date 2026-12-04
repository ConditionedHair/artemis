package com.github.conditioner.artemis.mod.impl.latency

import java.awt.Color

/** Client-thread owner of the request lifecycle and per-connection statistics. */
internal class LatencyState(private val request: (String) -> PingRequest) {
	private var session: Any? = null
	private var address: String? = null
	private var pending: PingRequest? = null
	private var started = 0L
	private var nextRequest: Long? = null
	private var count = 0L
	private var sum = 0.0
	var ping: Long? = null
		private set
	var highest = 0L
		private set
	val average: Long get() = if (count == 0L) 0L else (sum / count).toLong()

	fun tick(now: Long, session: Any?, address: String?, enabled: Boolean, interval: Long) {
		if (this.session !== session || this.address != address) {
			cancel()
			this.session = session
			this.address = address
			ping = null
			highest = 0
			count = 0
			sum = 0.0
			nextRequest = null
		}
		if (!enabled || session == null || address == null) {
			cancel()
			nextRequest = null
			return
		}
		pending?.let { active ->
			active.tick()
			if (active.complete || now - started >= 5_000) {
				if (active.complete) active.result?.takeIf { it >= 0 }?.let {
					ping = it
					highest = maxOf(highest, it)
					count++
					sum += it
				}
				cancel()
				nextRequest = now + interval.coerceIn(1_000, 5_000)
			}
		}
		if (pending == null && (nextRequest == null || now >= nextRequest!!)) {
			started = now
			pending = request(address)
		}
	}

	private fun cancel() {
		pending?.close()
		pending = null
	}

	fun text(template: String, singleplayer: Boolean = false, preview: Boolean = false): String {
		val current = if (preview) null else if (singleplayer) 0L else ping
		return template.replace("#ping", (current ?: -1).toString())
			.replace("#avg", (if (current == null) -1 else average).toString())
			.replace("#high", (if (current == null) -1 else highest).toString())
	}
}

internal object LatencyColor {
	private val stops = arrayOf(Color(0x1B7F3B), Color(0x55DD55), Color(0xFFD24A), Color(0xFF5555))

	fun forPing(ping: Long, alpha: Int): Color {
		val offset = ((ping - 30).toDouble() / 170).coerceIn(0.0, 1.0) * stops.lastIndex
		val index = offset.toInt().coerceAtMost(stops.lastIndex - 1)
		val fraction = offset - index
		fun channel(get: (Color) -> Int) =
			(get(stops[index]) * (1 - fraction) + get(stops[index + 1]) * fraction).toInt()
		return Color(channel { it.red }, channel { it.green }, channel { it.blue }, alpha.coerceIn(0, 255))
	}
}
