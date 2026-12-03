package com.github.conditioner.artemis.mod

import java.util.Collections
import java.util.HashMap

/** Named, runtime-typed settings. Only keys declared in the defaults can be updated. */
open class ModSettings(defaults: Map<String, Any?>) {
    private val settings = HashMap(defaults)

    /** Unknown keys are ignored rather than added. */
    open operator fun set(key: String, value: Any?) {
        settings.replace(key, value)
    }

    open operator fun get(key: String): Any? = settings[key]

    /** Casts without conversion; incompatible values throw ClassCastException. */
    open fun <T> get(key: String, type: Class<T>): T = type.cast(get(key))

    open fun getDouble(key: String): Double = get(key, Double::class.javaObjectType)

    open fun getBoolean(key: String): Boolean = get(key, Boolean::class.javaObjectType)

    open fun getInt(key: String): Int = get(key, Int::class.javaObjectType)

    /** Read-only live view. Values, including mutable positions, are not copied. */
    open fun asMap(): Map<String, Any?> = Collections.unmodifiableMap(settings)
}
