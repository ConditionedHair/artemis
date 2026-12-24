package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient

class ScreenHost(private val content: RetainedScreen?) {
	private var open = false

	val hasContent: Boolean = content != null

	init {
		content?.hosted = true
	}

	fun opened() {
		if (content == null || open) return
		open = true
		ReplacedScreens.attempt(content::opened)
	}

	fun closed() {
		if (content == null) return
		open = false
		content.cancelInteraction()
		ReplacedScreens.attempt(content::exit)
	}

	fun input(current: Boolean, action: Screen.() -> Unit) {
		when {
			content == null -> ScreenController.inputScreen?.action()
			current -> ReplacedScreens.attempt { content.action() }
		}
	}

	fun render(scope: (() -> Unit) -> Unit) {
		if (content == null) return
		ReplacedScreens.attempt {
			scope {
				ArtemisClient.platform.renderer.beginScreenLayer()
				content.renderScreen()
			}
		}
	}
}
