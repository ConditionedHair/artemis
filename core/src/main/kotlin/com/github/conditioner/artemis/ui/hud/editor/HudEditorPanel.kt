package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.style.Position

internal data class PanelPlace(val x: Double, val y: Double, val scale: Double)

internal abstract class HudEditorPanel(padding: Double, gap: Double) : ComponentWithChildren<ComponentStyles>() {
	init {
		layout { this.gap = Gap(gap) }
		style { this.padding = Padding(padding) }
		on<Pressed> { it.consume() }
	}

	protected fun moveTo(place: PanelPlace) {
		visible = place.scale > 0.0
		if (visible) scale = place.scale
		bounds.x = place.x
		bounds.y = place.y
	}

	protected fun backdrop(draw: Canvas.() -> Unit) =
		CustomWidget().configure {
			fill()
			enabled = false
			style { position = Position.ABSOLUTE }
			onRender(draw)
		}
}
