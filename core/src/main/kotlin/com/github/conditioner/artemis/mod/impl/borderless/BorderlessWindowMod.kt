package com.github.conditioner.artemis.mod.impl.borderless

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds

/** Converts Minecraft fullscreen transitions to a borderless desktop window. */
open class BorderlessWindowMod(
	private val window: () -> GameWindow = { ArtemisClient.platform.window }
) : Mod(), ModDescriptor by Companion {
	private var lastFullscreen = false
	private var windowedBounds: WindowBounds? = null

	init {
		EventManager.register(this, this::onTick)
	}

	open fun onTick(event: TickEvent) {
		val window = window()
		val fullscreen = window.isFullscreen
		if (fullscreen != lastFullscreen) {
			if (fullscreen) {
				// Also handle enabling the mod while Minecraft is already fullscreen.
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
		override val displayName = "Windowed Fullscreen"
		override val description get() = "Fullscreen without a mode switch."
		override val category get() = ModCategory.PERFORMANCE
		override val id = "WindowedFullscreen"
		override val supportedVersions get() = arrayOf("1.8.9")
	}
}
