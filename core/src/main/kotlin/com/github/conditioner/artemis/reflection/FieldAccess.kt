package com.github.conditioner.artemis.reflection

import java.lang.reflect.Field

/** Accessible declared field; access failures are logged rather than propagated. */
open class FieldAccess(private val field: Field) {
	init {
		field.isAccessible = true
	}

	open fun get(owner: Any?): Any? = loggedOrNull { field.get(owner) }

	open fun set(owner: Any?, value: Any?) {
		loggedOrNull { field.set(owner, value) }
	}
}
