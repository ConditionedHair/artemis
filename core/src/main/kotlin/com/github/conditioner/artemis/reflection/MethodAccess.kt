package com.github.conditioner.artemis.reflection

import java.lang.reflect.Method

open class MethodAccess(private val method: Method) {
	init {
		method.isAccessible = true
	}

	@JvmOverloads
	open fun invoke(owner: Any?, arguments: Array<out Any?>? = null): Any? =
		loggedOrNull { method.invoke(owner, *(arguments ?: emptyArray())) }

	open fun invoke(owner: Any?, firstArgument: Any?, vararg remaining: Any?): Any? =
		invoke(owner, arrayOf(firstArgument, *remaining))
}
