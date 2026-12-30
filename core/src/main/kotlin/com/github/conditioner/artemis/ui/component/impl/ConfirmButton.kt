package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.CursorExit
import com.github.conditioner.artemis.ui.render.GlyphShape

class ConfirmButton(
	private val label: String,
	private val question: String,
	glyph: GlyphShape? = null,
	private val action: () -> Unit,
) : Button(label, ButtonLook.DANGER, glyph) {
	init {
		on<Clicked> {
			val confirmed = text == question
			text = if (confirmed) label else question
			if (confirmed) action()
		}
		on<CursorExit> { text = label }
	}
}
