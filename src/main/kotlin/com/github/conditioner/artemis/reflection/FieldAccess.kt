package com.github.conditioner.artemis.reflection

import java.lang.reflect.Field

/** Accessible declared field; access failures are logged rather than propagated. */
open class FieldAccess(private val field: Field) {
    init {
        field.isAccessible = true
    }

    open fun get(owner: Any?): Any? =
        try {
            field.get(owner)
        } catch (failure: IllegalAccessException) {
            failure.printStackTrace()
            null
        }

    open fun set(owner: Any?, value: Any?) {
        try {
            field.set(owner, value)
        } catch (failure: IllegalAccessException) {
            failure.printStackTrace()
        }
    }
}
