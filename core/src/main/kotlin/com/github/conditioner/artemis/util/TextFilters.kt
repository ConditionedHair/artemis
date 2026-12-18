package com.github.conditioner.artemis.util

object TextFilters {
	const val NUMBERS = "1234567890"

	@JvmStatic
	fun retainCharacters(value: String, allowedCharacters: String): String = value.filter {
		it in allowedCharacters
	}
}
