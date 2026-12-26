package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.util.rainbow
import com.github.conditioner.artemis.util.withAlpha
import java.awt.Color

class ColorStyle internal constructor(
	val prefix: String,
	val color: Setting<Color>,
	val alpha: Setting<Int>,
	val chroma: Setting<Boolean>,
) {
	fun resolve(x: Double = 0.0, y: Double = 0.0): Color =
		base(x, y).withAlpha(alpha.value)

	fun base(x: Double = 0.0, y: Double = 0.0): Color = if (chroma.value) rainbow(x, y) else color.value
}
