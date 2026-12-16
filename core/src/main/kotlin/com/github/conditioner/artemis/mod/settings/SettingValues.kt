package com.github.conditioner.artemis.mod.settings

import java.util.Collections

/**
 * The raw persisted key-to-value map behind a mod's [Settings]: exactly what the settings file
 * holds. Only declared keys can be updated. Mod code reads and writes typed [Setting] properties
 * instead; this map exists for persistence and for legacy controls that address values by key.
 */
open class SettingValues(initial: Map<String, Any?> = emptyMap()) {
	private val values = initial.toMutableMap()

	/** Unknown keys are ignored rather than added. */
	open operator fun set(key: String, value: Any?) {
		values.replace(key, value)
	}

	open operator fun get(key: String): Any? = values[key]

	/** Adds a newly declared key, keeping any value this map already holds for it. */
	internal fun declare(key: String, default: Any?) {
		if (!values.containsKey(key)) values[key] = default
	}

	/** Read-only live view. Values, including mutable positions, are not copied. */
	open fun asMap(): Map<String, Any?> = Collections.unmodifiableMap(values)
}
