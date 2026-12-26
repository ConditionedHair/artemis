package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController

enum class HudPass {
	ALL,
	CACHED,
	LIVE,
}

fun HudMod.inPass(pass: HudPass): Boolean =
	when (pass) {
		HudPass.ALL -> true
		HudPass.CACHED -> !drawsLive
		HudPass.LIVE -> drawsLive
	}

class HudOverlayScreen : Screen(false) {
	var pass: HudPass = HudPass.ALL

	override fun init() = Unit

	override fun renderScreen() {
		val editingLayout = ScreenController.isScreenOpen<HudEditorScreen>()
		ModRegistry.findMods<HudMod>().forEach { mod ->
			if (firstRender) mod.beginRender()
			mod.showPreview = editingLayout
			if (mod.enabled.value && mod.inPass(pass)) mod.withLayout { draw(mod) }
		}
		firstRender = false
	}

	private fun draw(mod: HudMod) {
		if (mod.width <= 0.0 || mod.height <= 0.0) return
		val position = mod.position.value
		val scale = mod.scale.value * (mod.realWidth / mod.width)
		mod.draw(Canvas(ScreenController.renderer, position.absoluteX(mod), position.absoluteY(mod), scale))
	}

	companion object {
		private var firstRender = true
	}
}
