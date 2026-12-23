package com.github.conditioner.artemis.input

object InputGeneration {
	var current: Long = 0
		private set

	fun bump() {
		current++
	}
}
