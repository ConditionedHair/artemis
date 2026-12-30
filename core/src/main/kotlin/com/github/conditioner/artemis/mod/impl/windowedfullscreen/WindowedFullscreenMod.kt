package com.github.conditioner.artemis.mod.impl.windowedfullscreen

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds

class WindowedFullscreenMod(
	private val window: () -> GameWindow = { ArtemisClient.platform.window }
) : Mod(), ModDescriptor by Companion {
	private var lastFullscreen = false
	private var windowedBounds: WindowBounds? = null

	init {
		EventManager.register(this::onTick)
	}

	fun onTick(event: TickEvent) {
		val window = window()
		val fullscreen = window.isFullscreen
		if (fullscreen != lastFullscreen) {
			if (fullscreen) {
				if (windowedBounds == null) windowedBounds = window.bounds
				window.enterBorderless()
			} else {
				windowedBounds?.let(window::restoreWindow)
			}
			lastFullscreen = fullscreen
		} else if (!fullscreen) {
			windowedBounds = window.bounds
		}
	}

	companion object : ModDescriptor {
		override val id = "WindowedFullscreen"
		override val displayName = "Windowed Fullscreen"
		override val description = "Fullscreen without a mode switch."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)

	}
}
