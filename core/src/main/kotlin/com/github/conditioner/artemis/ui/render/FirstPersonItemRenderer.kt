package com.github.conditioner.artemis.ui.render

/** Native first-person item transform after shared animation policy selects the swing. */
interface FirstPersonItemRenderer {
	fun transform(equipProgress: Float, swingProgress: Float)
}
