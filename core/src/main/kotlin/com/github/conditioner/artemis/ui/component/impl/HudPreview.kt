package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.util.ImageResources

class HudPreview(private val hud: HudMod) : Component<ComponentStyles>() {
	override fun render(renderer: GuiRenderer) {
		val width = right - left
		val height = bottom - top
		if (width <= 0.0 || height <= 0.0) return
		drawWorld(renderer, width, height)
		val previous = hud.showPreview
		hud.showPreview = true
		try {
			ScreenController.withBaseRenderer { hud.withLayout { drawHud(renderer, width, height) } }
		} finally {
			hud.showPreview = previous
		}
	}

	private fun drawWorld(renderer: GuiRenderer, width: Double, height: Double) {
		val texelsPerUnit = minOf(WORLD_WIDTH / width, WORLD_HEIGHT / height)
		val shownWidth = width * texelsPerUnit
		val shownHeight = height * texelsPerUnit
		renderer.drawImage(
			ImageResources.texture(WORLD, texelsPerUnit),
			left,
			top,
			width,
			height,
			(WORLD_WIDTH - shownWidth) / 2,
			(WORLD_HEIGHT - shownHeight) / 2,
			shownWidth,
			shownHeight,
			WORLD_WIDTH,
			WORLD_HEIGHT,
		)
	}

	private fun drawHud(renderer: GuiRenderer, width: Double, height: Double) {
		if (hud.width <= 0.0 || hud.height <= 0.0) return
		val margin = MARGIN * worldScale
		val fit = minOf((width - margin * 2) / hud.width, (height - margin * 2) / hud.height, LARGEST * worldScale)
		val x = left + (width - hud.width * fit) / 2
		val y = top + (height - hud.height * fit) / 2
		hud.draw(Canvas(renderer.hudRenderer, x, y, fit))
	}

	companion object {
		const val WORLD = "preview-world.jpg"
		private const val WORLD_WIDTH = 1120.0
		private const val WORLD_HEIGHT = 630.0
		private const val MARGIN = 8.0
		private const val LARGEST = 1.5
	}
}
