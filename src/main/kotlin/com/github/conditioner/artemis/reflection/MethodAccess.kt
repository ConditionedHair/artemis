package com.github.conditioner.artemis.reflection

import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/** Accessible declared method; invocation failures are logged and return null. */
open class MethodAccess(private val method: Method) {
    init {
        method.isAccessible = true
    }

    /** A null Java argument array has reflection's conventional zero-argument meaning. */
    @JvmOverloads
    open fun invoke(owner: Any?, arguments: Array<out Any?>? = null): Any? =
        try {
            method.invoke(owner, *(arguments ?: emptyArray()))
        } catch (failure: InvocationTargetException) {
            failure.printStackTrace()
            null
        } catch (failure: IllegalAccessException) {
            failure.printStackTrace()
            null
        }

    /** Retains convenient individual arguments for both Java and Kotlin callers. */
    open fun invoke(owner: Any?, firstArgument: Any?, vararg remaining: Any?): Any? =
        invoke(owner, arrayOf(firstArgument, *remaining))
}
