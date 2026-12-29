package com.github.conditioner.artemis.mod.impl.skinlayers

class SkinCache<T : Any>(
	private val capacity: Int = DEFAULT_CAPACITY,
	private val create: (SkinMask) -> T,
	private val release: (T) -> Unit = {},
) {
	private class Entry<T>(val mask: SkinMask, val value: T)

	private val entries = LinkedHashMap<Any, Entry<T>>(16, 0.75f, true)

	operator fun get(key: Any, mask: SkinMask): T {
		val cached = entries[key]
		if (cached?.mask === mask) return cached.value
		cached?.let { release(it.value) }
		val created = Entry(mask, create(mask))
		entries[key] = created
		if (entries.size > capacity) {
			val eldest = entries.entries.iterator()
			release(eldest.next().value.value)
			eldest.remove()
		}
		return created.value
	}

	private companion object {
		const val DEFAULT_CAPACITY = 1024
	}
}
