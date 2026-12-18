package com.github.conditioner.artemis.input

object InputGeneration {
	@get:JvmStatic
	var current: Long = 0
		private set

	@JvmStatic
	fun bump() {
		current++
	}
}
