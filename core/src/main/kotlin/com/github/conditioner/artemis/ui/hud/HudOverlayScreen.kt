package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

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

	override fun renderScreen() {
		val editingLayout = ScreenController.isScreenOpen<HudEditorScreen>()
		ModRegistry.findMods<HudMod>().forEach { mod ->
			if (firstRender) mod.beginRender()
			mod.showPreview = editingLayout
			if (mod.enabled.value && mod.inPass(pass)) addHudModule(mod)
		}
		firstRender = false
		render()
	}

	private fun addHudModule(mod: HudMod) {
		if (mod.width <= 0.0 || mod.height <= 0.0) return
		val scale = mod.scale.value
		val scaleX = scale * (mod.realWidth / mod.width)
		val scaleY = scale * (mod.realHeight / mod.height)
		val position = mod.position.value
		val moduleGroup =
			ElementGroup(
				position.absoluteX(mod),
				position.absoluteY(mod),
				scaleX,
				scaleY,
				Color.WHITE,
			)
		addChild(moduleGroup)
		mod.buildContent(moduleGroup)
	}

	companion object {
		private var firstRender = true
	}
}
