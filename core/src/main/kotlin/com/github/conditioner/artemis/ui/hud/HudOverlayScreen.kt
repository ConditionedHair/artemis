package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.FadedRenderer
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController

class HudOverlayScreen : Screen(false) {
	private val presence = HashMap<HudMod, Animated>()

	override fun init() = Unit

	override fun renderScreen() {
		val editingLayout = ScreenController.isScreenOpen<HudEditorScreen>()
		ModRegistry.findMods<HudMod>().forEach { mod ->
			if (firstRender) mod.beginRender()
			mod.showPreview = editingLayout
			val opacity = opacity(mod)
			if (opacity > 0.0) mod.withLayout { draw(mod, opacity) }
		}
		firstRender = false
	}

	private fun opacity(mod: HudMod): Double {
		val target = if (mod.enabled.value) 1.0 else 0.0
		val shown = presence.getOrPut(mod) { Animated(target, essential = true) }
		shown.animateTo(target, if (mod.enabled.value) MotionToken.ARRIVE else MotionToken.EXIT)
		return shown.value
	}

	private fun draw(mod: HudMod, opacity: Double) {
		if (mod.width <= 0.0 || mod.height <= 0.0) return
		val position = mod.position.value
		val shift = HudGlide.shift(mod)
		val scale = mod.scale.value * shift.scale * (mod.realWidth / mod.width)
		val base = ScreenController.renderer.hudRenderer
		val renderer = if (opacity < 1.0) FadedRenderer(base).apply { alpha = opacity } else base
		mod.draw(Canvas(renderer, position.absoluteX(mod) + shift.x, position.absoluteY(mod) + shift.y, scale))
	}

	companion object {
		private var firstRender = true
	}
}
