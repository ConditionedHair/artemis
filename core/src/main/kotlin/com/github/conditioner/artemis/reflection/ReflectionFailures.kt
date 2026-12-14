package com.github.conditioner.artemis.reflection

/** Logs reflection failures and reports them as absence rather than propagating. */
internal inline fun <T> loggedOrNull(block: () -> T): T? =
	try {
		block()
	} catch (failure: ReflectiveOperationException) {
		failure.printStackTrace()
		null
	}
