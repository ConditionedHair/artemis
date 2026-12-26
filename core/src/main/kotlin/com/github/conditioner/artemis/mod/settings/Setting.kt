package com.github.conditioner.artemis.mod.settings

import kotlin.reflect.KProperty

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

		fun reset() {
			owner.values[key] = createStored()
		}

		internal fun defaultStored(): Any? = createStored()

		operator fun getValue(thisRef: Any?, property: KProperty<*>): T = value

		operator fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
			this.value = value
		}

		override fun toString(): String = "Setting($key=$value)"
	}
