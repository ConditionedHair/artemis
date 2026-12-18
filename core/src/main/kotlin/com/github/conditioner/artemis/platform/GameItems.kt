package com.github.conditioner.artemis.platform

interface GameItems {
	fun createStack(id: String, count: Int = 1, damage: Int = 0): GameItemStack
}
