package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.BladeMark
import com.github.conditioner.artemis.ui.render.FlaredWordmark
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme

class Lockup : Component<ComponentStyles>() {
	override fun intrinsicSize(renderer: GuiRenderer) = Size(MARK_SIZE + GAP + FlaredWordmark.WIDTH * WORD_SCALE, MARK_SIZE)

	override fun render(renderer: GuiRenderer) {
		val markScale = MARK_SIZE / BladeMark.GRID * worldScale
		BladeMark.drawCompact(renderer, BladeMark.Placement(left + MARK_SIZE / 2 * worldScale, top, markScale), colorScheme.white)
		FlaredWordmark.draw(
			renderer,
			left + (MARK_SIZE + GAP + FlaredWordmark.WIDTH * WORD_SCALE / 2) * worldScale,
			top + BASELINE * worldScale,
			WORD_SCALE * worldScale,
		) { colorScheme.white }
	}

	private companion object {
		const val MARK_SIZE = 10.0
		const val GAP = 6.0
		const val BASELINE = 7.9
		const val WORD_SCALE = 0.2
	}
}
