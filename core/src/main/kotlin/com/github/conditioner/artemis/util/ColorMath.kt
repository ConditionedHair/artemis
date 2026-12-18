package com.github.conditioner.artemis.util

import java.awt.Color

object ColorMath {
	@JvmStatic
	fun multiply(base: Color, tint: Color): Color =
		Color(
			base.red * tint.red / 255,
			base.green * tint.green / 255,
			base.blue * tint.blue / 255,
			base.alpha * tint.alpha / 255,
		)
}
