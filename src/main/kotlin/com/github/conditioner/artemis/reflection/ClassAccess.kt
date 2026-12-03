package com.github.conditioner.artemis.reflection

/** Exact declared-member lookup. Missing classes or members are logged and return null. */
open class ClassAccess private constructor(val type: Class<*>) {
    /** Nullable arrays preserve Java reflection's zero-parameter lookup convention. */
    @JvmOverloads
    open fun getMethod(
        methodName: String,
        parameterTypes: Array<out Class<*>>? = null,
    ): MethodAccess? =
        try {
            MethodAccess(type.getDeclaredMethod(methodName, *(parameterTypes ?: emptyArray())))
        } catch (failure: NoSuchMethodException) {
            failure.printStackTrace()
            null
        }

    open fun getMethod(
        methodName: String,
        firstType: Class<*>,
        vararg remaining: Class<*>,
    ): MethodAccess? = getMethod(methodName, arrayOf(firstType, *remaining))

    open fun getField(fieldName: String): FieldAccess? =
        try {
            FieldAccess(type.getDeclaredField(fieldName))
        } catch (failure: NoSuchFieldException) {
            failure.printStackTrace()
            null
        }

    @JvmOverloads
    open fun getConstructor(parameterTypes: Array<out Class<*>>? = null): ConstructorAccess? =
        try {
            ConstructorAccess(type.getConstructor(*(parameterTypes ?: emptyArray())))
        } catch (failure: NoSuchMethodException) {
            failure.printStackTrace()
            null
        }

    open fun getConstructor(firstType: Class<*>, vararg remaining: Class<*>): ConstructorAccess? =
        getConstructor(arrayOf(firstType, *remaining))

    companion object {
        @JvmStatic
        fun getAccess(className: String): ClassAccess? =
            try {
                ClassAccess(Class.forName(className))
            } catch (failure: ClassNotFoundException) {
                failure.printStackTrace()
                assert(false) { failure }
                null
            }

        @JvmStatic
        fun getClass(className: String): Class<*>? =
            try {
                Class.forName(className)
            } catch (failure: ClassNotFoundException) {
                failure.printStackTrace()
                null
            }
    }
}
