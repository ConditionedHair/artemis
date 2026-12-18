package com.github.conditioner.artemis.mod.settings

import java.util.Collections

open class SettingValues(initial: Map<String, Any?> = emptyMap()) {
	private val values = initial.toMutableMap()

	open operator fun set(key: String, value: Any?) {
		values.replace(key, value)
	}

	open operator fun get(key: String): Any? = values[key]

	internal fun declare(key: String, default: Any?) {
		if (!values.containsKey(key)) values[key] = default
	}

	open fun asMap(): Map<String, Any?> = Collections.unmodifiableMap(values)
}
