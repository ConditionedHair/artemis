package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.ui.hud.HudOverlayScreen
import com.github.conditioner.artemis.ui.hud.HudPass
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.cache.HudCaching
import com.github.conditioner.artemis.ui.render.cache.HudLayer

object ScreenController {
	private val screens = mutableListOf<Screen>()
	private var inputScreenOpen = false
	private var inputScreenNeedsUpdate = false
	private var installedRenderer: GuiRenderer? = null
	private var renderingRenderer: GuiRenderer? = null
	private var hudCacheInUse = false

	fun registerEvents() {
		EventManager.register(this::render)
		EventManager.register(this::keyPressed)
		EventManager.register(this::keyReleased)
	}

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

	val activeScreens: List<Screen>
		get() = screens.toList()

	val inputScreen: Screen?
		get() = screens.lastOrNull { it.capturesGameInput }

	fun show(screen: Screen) {
		if (screen.capturesGameInput) (inputScreen as? RetainedScreen)?.cancelInteraction()
		screens.add(screen)
		screen.init()
		inputScreenNeedsUpdate = true
	}

	fun close(screen: Screen?) {
		if (screen != null && screens.remove(screen)) {
			(screen as? RetainedScreen)?.cancelInteraction()
			screen.exit()
			inputScreenNeedsUpdate = true
		}
	}

	inline fun <reified T : Screen> isScreenOpen(): Boolean = activeScreens.any { it is T }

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
				if (screen is HudOverlayScreen) renderHud(screen) else renderPass(screen)
			} finally {
				renderingRenderer = previous
			}
		}
	}

	private fun renderPass(screen: Screen) {
		screen.preRender()
		screen.renderScreen()
	}

	private fun renderHud(screen: HudOverlayScreen) {
		val cache = renderer.layerCache?.takeIf { OptimizationsMod.instance?.hudCachingActive == true }
		if (cache == null) {
			releaseHudCache()
			screen.pass = HudPass.ALL
			renderPass(screen)
			return
		}
		hudCacheInUse = true
		val frame = cache.frame(HudLayer.ARTEMIS).copy(forceLive = isScreenOpen<HudEditorScreen>())
		val decision = HudCaching.policy.decide(HudLayer.ARTEMIS, frame)
		try {
			cache.draw(HudLayer.ARTEMIS, decision) {
				screen.pass = HudPass.CACHED
				renderPass(screen)
			}
			screen.pass = HudPass.LIVE
			renderPass(screen)
		} finally {
			screen.pass = HudPass.ALL
		}
	}

	private fun releaseHudCache() {
		if (!hudCacheInUse) return
		hudCacheInUse = false
		renderer.layerCache?.release()
		HudCaching.policy.invalidateAll()
	}

	fun keyPressed(event: KeyPressEvent) {
		inputScreen?.keyTyped(event.key, event.character, event.isRepeatEvent)
	}

	fun keyReleased(event: KeyReleaseEvent) {
		inputScreen?.keyReleased(event.key)
	}
}
