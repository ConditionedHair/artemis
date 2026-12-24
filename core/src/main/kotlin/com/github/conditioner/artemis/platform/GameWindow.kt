package com.github.conditioner.artemis.platform

interface GameWindow {
	val isFullscreen: Boolean
	val isActive: Boolean
	val bounds: WindowBounds

	fun enterBorderless()

	fun restoreWindow(bounds: WindowBounds)
}

data class WindowBounds(val x: Int, val y: Int, val width: Int, val height: Int)
