package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles

class Glyph(private val shape: GlyphShape, private val size: Double = 10.0) : Component<ComponentStyles>() {
	override fun intrinsicSize(renderer: GuiRenderer) = Size(size, size)

	override fun render(renderer: GuiRenderer) {
		Glyphs.draw(renderer, shape, left, top, minOf(right - left, bottom - top), styles.color)
	}
}
