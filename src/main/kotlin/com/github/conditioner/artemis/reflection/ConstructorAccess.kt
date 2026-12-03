package com.github.conditioner.artemis.reflection

import java.lang.reflect.Constructor
import java.lang.reflect.InvocationTargetException

/** Accessible constructor; construction failures are logged and return null. */
open class ConstructorAccess(private val constructor: Constructor<*>) {
    init {
        constructor.isAccessible = true
    }

    /** A null Java argument array has reflection's conventional zero-argument meaning. */
    @JvmOverloads
    open fun newInstance(arguments: Array<out Any?>? = null): Any? =
        try {
            constructor.newInstance(*(arguments ?: emptyArray()))
        } catch (failure: InvocationTargetException) {
            failure.printStackTrace()
            null
        } catch (failure: InstantiationException) {
            failure.printStackTrace()
            null
        } catch (failure: IllegalAccessException) {
            failure.printStackTrace()
            null
        }

    open fun newInstance(firstArgument: Any?, vararg remaining: Any?): Any? =
        newInstance(arrayOf(firstArgument, *remaining))
}
