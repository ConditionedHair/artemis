package com.github.conditioner.artemis.reflection

import java.lang.reflect.Constructor

/** Accessible constructor; construction failures are logged and return null. */
open class ConstructorAccess(private val constructor: Constructor<*>) {
	init {
		constructor.isAccessible = true
	}

	/** A null Java argument array has reflection's conventional zero-argument meaning. */
	@JvmOverloads
	open fun newInstance(arguments: Array<out Any?>? = null): Any? =
		loggedOrNull { constructor.newInstance(*(arguments ?: emptyArray())) }

	open fun newInstance(firstArgument: Any?, vararg remaining: Any?): Any? =
		newInstance(arrayOf(firstArgument, *remaining))
}
