package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Renderer
import com.github.conditioner.artemis.ui.chrome.ScreenBackground

/** Native settings remain native screens, with chrome that belongs to the client. */
object NativeScreenBackground {
	private val renderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }

	@JvmStatic
	fun draw(width: Int, height: Int) {
		ScreenBackground.draw(renderer, width, height)
	}
}
