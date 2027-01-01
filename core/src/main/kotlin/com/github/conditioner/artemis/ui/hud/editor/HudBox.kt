package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.hud.HudGlide

private const val FIRST_THIRD = 0.3333333432674408
private const val SECOND_THIRD = 0.6666666865348816

internal class HudBox(val mod: HudMod, val x: Double, val y: Double, val width: Double, val height: Double) {
	val right = x + width
	val bottom = y + height

	val hasContent = width.isFinite() && height.isFinite() && width > 0.0 && height > 0.0

	fun contains(pointX: Double, pointY: Double) = pointX > x && pointX < right && pointY > y && pointY < bottom

	val chipFitsAbove: Boolean
		get() = y - FRAME - CHIP_SPACE >= 0.0

	companion object {
		const val FRAME = 2.0
		const val CHIP_HEIGHT = 13.0
		const val CHIP_GAP = 4.0
		const val CHIP_SPACE = CHIP_HEIGHT + CHIP_GAP
	}
}

internal fun HudMod.box(): HudBox = withLayout {
	val position = position.value
	val shift = HudGlide.shift(this)
	val scale = scale.value * shift.scale
	HudBox(this, position.absoluteX(this) + shift.x, position.absoluteY(this) + shift.y, realWidth * scale, realHeight * scale)
}

internal fun HudMod.moveTo(x: Double, y: Double) = withLayout {
	val anchor =
		ScreenPosition.Anchor.at(
			anchorOffset((x + realWidth / 2) / platform.scaledWidth),
			anchorOffset((y + realHeight / 2) / platform.scaledHeight),
		)
	val topLeft = ScreenPosition(x / platform.scaledWidth, y / platform.scaledHeight, ScreenPosition.Anchor.TOP_LEFT)
	position.value = topLeft.updateAnchor(checkNotNull(anchor), this)
}

private fun anchorOffset(relativeCentre: Double): Double =
	when {
		relativeCentre > SECOND_THIRD -> 1.0
		relativeCentre > FIRST_THIRD -> 0.5
		else -> 0.0
	}
