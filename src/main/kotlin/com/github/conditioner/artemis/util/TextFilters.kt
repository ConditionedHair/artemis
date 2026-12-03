package com.github.conditioner.artemis.util

/** Character filtering without interpreting the allowed characters as a regular expression. */
object TextFilters {
    const val NUMBERS = "1234567890"

    /** Retains allowed UTF-16 characters, preserving their order and duplicates. */
    @JvmStatic
    fun retainCharacters(value: String, allowedCharacters: String): String = value.filter {
        it in allowedCharacters
    }
}
