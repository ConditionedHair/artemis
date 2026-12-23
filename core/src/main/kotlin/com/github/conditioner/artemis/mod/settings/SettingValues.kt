package com.github.conditioner.artemis.mod.settings

import java.util.Collections

class SettingValues(initial: Map<String, Any?> = emptyMap()) {
	private val values = initial.toMutableMap()

	operator fun set(key: String, value: Any?) {
		values.replace(key, value)
	}

	operator fun get(key: String): Any? = values[key]

	internal fun declare(key: String, default: Any?) {
		if (!values.containsKey(key)) values[key] = default
	}

	fun asMap(): Map<String, Any?> = Collections.unmodifiableMap(values)
}
