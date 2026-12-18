package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.MouseClickEvent
import com.github.conditioner.artemis.event.impl.MouseDragEvent
import com.github.conditioner.artemis.event.impl.MouseReleaseEvent
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.ui.render.GuiRenderer

object ScreenController {
	private val screens = mutableListOf<Screen>()
	private var inputScreenOpen = false
	private var inputScreenNeedsUpdate = false
	private var installedRenderer: GuiRenderer? = null
	private var renderingRenderer: GuiRenderer? = null

	fun registerEvents() {
		EventManager.register(this, this::render)
		EventManager.register(this, this::mouseClicked)
		EventManager.register(this, this::mouseDragged)
		EventManager.register(this, this::mouseReleased)
		EventManager.register(this, this::keyPressed)
	}

	@get:JvmStatic
	@set:JvmStatic
	var renderer: GuiRenderer
		get() =
			renderingRenderer ?: installedRenderer
				?: throw NullPointerException("GUI renderer has not been installed")
		set(value) {
			installedRenderer = value
		}

	internal fun <T> withBaseRenderer(action: () -> T): T {
		val previous = renderingRenderer
		try {
			renderingRenderer = installedRenderer
			return action()
		} finally {
			renderingRenderer = previous
		}
	}

	@get:JvmStatic
	val activeScreens: List<Screen>
		get() = screens.toList()

	@get:JvmStatic
	val inputScreen: Screen?
		get() = screens.lastOrNull { it.capturesGameInput }

	@JvmStatic
	fun show(screen: Screen) {
		if (screen.capturesGameInput) (inputScreen as? RetainedScreen)?.cancelInteraction()
		screens.add(screen)
		screen.init()
		inputScreenNeedsUpdate = true
	}

	@JvmStatic
	fun close(screen: Screen?) {
		if (screen != null && screens.remove(screen)) {
			(screen as? RetainedScreen)?.cancelInteraction()
			screen.exit()
			inputScreenNeedsUpdate = true
		}
	}

	@JvmStatic fun isScreenOpen(type: Class<out Screen>): Boolean = screens.any(type::isInstance)

	private fun synchronizeInputScreen() {
		val inputRequired = screens.any { it.capturesGameInput }
		if (inputRequired && !inputScreenOpen) {
			ArtemisClient.platform.openClientScreen()
			inputScreenOpen = true
		} else if (!inputRequired && inputScreenOpen) {
			ArtemisClient.platform.displayScreen(null)
			inputScreenOpen = false
		}
		inputScreenNeedsUpdate = false
	}

	@JvmStatic
	fun render(event: RenderGuiEvent) {
		if (inputScreenNeedsUpdate) synchronizeInputScreen()
		for (screen in activeScreens) {
			val previous = renderingRenderer
			try {
				val installed = checkNotNull(installedRenderer) { "GUI renderer has not been installed" }
				renderingRenderer =
					if (screen is MenuScreen || screen is HudEditorScreen) installed.menuRenderer
					else installed
				renderer.beginScreenLayer()
				screen.preRender()
				screen.renderScreen()
			} finally {
				renderingRenderer = previous
			}
		}
	}

	@JvmStatic
	fun mouseClicked(event: MouseClickEvent) {
		inputScreen?.mouseClicked(event.button, InputState.mouseX, InputState.mouseY)
	}

	@JvmStatic
	fun mouseDragged(event: MouseDragEvent) {
		inputScreen?.mouseDragged(event.button, InputState.mouseX, InputState.mouseY)
	}

	@JvmStatic
	fun mouseReleased(event: MouseReleaseEvent) {
		inputScreen?.mouseReleased(event.button, InputState.mouseX, InputState.mouseY)
	}

	@JvmStatic
	fun keyPressed(event: KeyPressEvent) {
		inputScreen?.keyTyped(event.key, event.character, event.isRepeatEvent)
	}
}
