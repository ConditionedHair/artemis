package com.github.conditioner.artemis.reflection

import java.lang.reflect.Constructor

open class ConstructorAccess(private val constructor: Constructor<*>) {
	init {
		constructor.isAccessible = true
	}

	@JvmOverloads
	open fun newInstance(arguments: Array<out Any?>? = null): Any? =
		loggedOrNull { constructor.newInstance(*(arguments ?: emptyArray())) }

	open fun newInstance(firstArgument: Any?, vararg remaining: Any?): Any? =
		newInstance(arrayOf(firstArgument, *remaining))
}
