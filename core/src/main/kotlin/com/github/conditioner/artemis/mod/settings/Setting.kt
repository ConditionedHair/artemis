package com.github.conditioner.artemis.mod.settings

import kotlin.reflect.KProperty

/**
 * One declared setting with a typed [value]. [key] is only the setting's name in the settings
 * file; code reads and writes the setting through this object, never through the key.
 *
 * Values are read from and written to the owner's live [Settings.values] on every access, so
 * replacing those values (loading, resetting) is visible immediately. The persisted representation
 * is the one the setting was declared with, which keeps existing files valid.
 */
open class Setting<T>
	internal constructor(
		private val owner: Settings,
		val key: String,
		private val createStored: () -> Any?,
		private val decode: (Any?) -> T,
		private val encode: (T) -> Any?,
	) {
		var value: T
			get() = decode(owner.values[key] ?: createStored())
			set(value) {
				owner.values[key] = encode(value)
			}

		/** A fresh default in its persisted representation; mutable defaults are never shared. */
		internal fun defaultStored(): Any? = createStored()

		operator fun getValue(thisRef: Any?, property: KProperty<*>): T = value

		operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
			this.value = value
		}

		override fun toString(): String = "Setting($key=$value)"
	}
