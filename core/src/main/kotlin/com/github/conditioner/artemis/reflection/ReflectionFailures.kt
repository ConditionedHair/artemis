package com.github.conditioner.artemis.reflection

internal inline fun <T> loggedOrNull(block: () -> T): T? =
	try {
		block()
	} catch (failure: ReflectiveOperationException) {
		failure.printStackTrace()
		null
	}
