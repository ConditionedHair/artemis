package com.github.conditioner.artemis.platform

interface EnderChestSource {
	val world: Any?

	fun window(screen: Any?): EnderChestWindow?
}
