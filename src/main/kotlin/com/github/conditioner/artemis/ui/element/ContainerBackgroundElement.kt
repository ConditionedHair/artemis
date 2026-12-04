package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Three-row chest background, using the active resource pack without the lower player inventory. */
class ContainerBackgroundElement(private val texture: Any, private val titled: Boolean) :
	DrawableElement("container", 0.0, 0.0, 1.0, 1.0, Color.WHITE) {
	private val header = if (titled) 17.0 else 7.0

	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		fun strip(y: Double, sourceY: Double, height: Double) {
			ScreenController.renderer.drawImage(
				texture, left, top + y * yScale, 176.0 * xScale, height * yScale,
				0.0, sourceY, 176.0, height, 256.0, 256.0,
			)
		}
		strip(0.0, 0.0, header)
		strip(header, 17.0, 54.0)
		strip(header + 54.0, 215.0, 7.0)
	}

	override val width: Double get() = 176.0 * xScale
	override val height: Double get() = (header + 61.0) * yScale
}
