package com.github.conditioner.artemis.ui.render.cache

class TextMeshCacheIndex<H : Any>(
	private val idleNanos: Long = 10_000_000_000,
	private val checkIntervalNanos: Long = 1_000_000_000,
	private val capacity: Int = 4096,
) {
	sealed interface Lookup<out H> {
		data class Hit<H>(
			val handle: H,
			val advance: Float,
		) : Lookup<H>

		object Record : Lookup<Nothing>

		object Bypass : Lookup<Nothing>
	}

	private class Entry<H>(
		val handle: H,
		val advance: Float,
		var lastUsed: Long,
	)

	private val stored = LinkedHashMap<TextMeshKey, Entry<H>>(64, 0.75f, true)
	private val seenOnce = HashMap<TextMeshKey, Long>()
	private var lastEvictionCheck: Long? = null

	val size: Int
		get() = stored.size

	fun lookup(
		key: TextMeshKey,
		now: Long,
	): Lookup<H> {
		if (!key.cacheable) return Lookup.Bypass
		stored[key]?.let {
			it.lastUsed = now
			return Lookup.Hit(it.handle, it.advance)
		}
		val firstSeen = seenOnce[key]
		if (firstSeen != null && now - firstSeen <= idleNanos) {
			seenOnce.remove(key)
			return Lookup.Record
		}
		seenOnce[key] = now
		return Lookup.Bypass
	}

	fun store(
		key: TextMeshKey,
		handle: H,
		advance: Float,
		now: Long,
	): List<H> {
		seenOnce.remove(key)
		val evicted = mutableListOf<H>()
		stored.remove(key)?.let { evicted += it.handle }
		while (stored.size >= capacity) {
			val eldest = stored.entries.iterator()
			if (!eldest.hasNext()) break
			evicted += eldest.next().value.handle
			eldest.remove()
		}
		stored[key] = Entry(handle, advance, now)
		return evicted
	}

	fun evictIdle(now: Long): List<H> {
		val last = lastEvictionCheck
		if (last != null && now - last < checkIntervalNanos) return emptyList()
		lastEvictionCheck = now
		seenOnce.values.removeAll { now - it > idleNanos }
		val evicted = mutableListOf<H>()
		val entries = stored.values.iterator()
		while (entries.hasNext()) {
			val entry = entries.next()
			if (now - entry.lastUsed > idleNanos) {
				evicted += entry.handle
				entries.remove()
			}
		}
		return evicted
	}

	fun clear(): List<H> {
		val handles = stored.values.map { it.handle }
		stored.clear()
		seenOnce.clear()
		return handles
	}
}
