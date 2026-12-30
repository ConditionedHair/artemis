package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.splash.SplashAnimation
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.render.state.GuiRenderState
import net.minecraft.client.gui.screens.LoadingOverlay

internal object Minecraft12110Splash {
	private const val RELOAD_FADE_MILLIS = 500.0
	private const val SCREEN_VISIBLE = 1F
	private const val OVERLAY_GONE = 2F

	private var overlay: LoadingOverlay? = null
	private var animation: SplashAnimation? = null
	private var failed = false

	fun report(progress: Float) = guarded { current()?.report(progress.toDouble()) }

	fun complete() = guarded { current()?.complete() }

	fun fadeOut(vanilla: Float): Float {
		val splash = animation
		return when {
			vanilla < 0F || failed || splash == null -> vanilla
			splash.finished -> OVERLAY_GONE
			splash.entering -> SCREEN_VISIBLE
			else -> 0F
		}
	}

	fun backgroundAlpha(vanilla: Int): Int = if (failed || animation == null) vanilla else 0

	fun draw(graphics: GuiGraphics, elements: GuiRenderState) = guarded {
		val splash = current() ?: return
		val platform = ArtemisClient.platform as Minecraft12110Platform
		platform.render(graphics, elements) {
			platform.renderer.beginScreenLayer()
			splash.draw(platform.renderer.menuRenderer, platform.scaledWidth, platform.scaledHeight)
		}
	}

	private fun current(): SplashAnimation? {
		val game = Minecraft.getInstance()
		val active = game.overlay as? LoadingOverlay
		if (active !== overlay) {
			overlay = active
			animation = active?.let { SplashAnimation(if (game.isGameLoadFinished) RELOAD_FADE_MILLIS else 0.0) }
		}
		return animation
	}

	private inline fun guarded(action: () -> Unit) {
		if (failed) return
		try {
			action()
		} catch (failure: Throwable) {
			failed = true
			overlay = null
			animation = null
			System.err.println("[Artemis] Splash screen turned off: $failure")
		}
	}
}
