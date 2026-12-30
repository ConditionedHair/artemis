package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient

class ScreenPosition(
	var x: Double,
	var y: Double,
	anchor: Anchor?,
) {
	var anchor: Anchor? = anchor
		private set

	fun matches(other: ScreenPosition): Boolean = x == other.x && y == other.y && anchor == other.anchor

	fun insetFromEdges() {
		x = inset(x, requiredAnchor.xOffset, INSET_X)
		y = inset(y, requiredAnchor.yOffset, INSET_Y)
	}

	private fun inset(value: Double, offset: Double, distance: Double): Double =
		when {
			offset == 0.0 && value == 0.0 -> distance
			offset == 1.0 && value == 1.0 -> 1.0 - distance
			else -> value
		}

	private val requiredAnchor: Anchor
		get() = requireNotNull(anchor) { "Hud position has no anchor" }

	fun absoluteX(mod: HudMod): Double =
		x * ArtemisClient.platform.scaledWidth -
			requiredAnchor.xOffset * mod.realWidth * mod.scale.value

	fun absoluteY(mod: HudMod): Double =
		y * ArtemisClient.platform.scaledHeight -
			requiredAnchor.yOffset * mod.realHeight * mod.scale.value

	fun adjust(deltaX: Double, deltaY: Double): ScreenPosition {
		val platform = ArtemisClient.platform
		x += deltaX / platform.scaledWidth
		y += deltaY / platform.scaledHeight
		return this
	}

	fun updateAnchor(anchor: Anchor, mod: HudMod): ScreenPosition {
		val scale = mod.scale.value
		x +=
			(anchor.xOffset - requiredAnchor.xOffset) * mod.realWidth * scale /
			ArtemisClient.platform.scaledWidth
		y +=
			(anchor.yOffset - requiredAnchor.yOffset) * mod.realHeight * scale /
			ArtemisClient.platform.scaledHeight
		this.anchor = anchor
		return this
	}

	companion object {
		const val INSET_X = 0.0215
		const val INSET_Y = 0.038
	}

	enum class Anchor(val xOffset: Double, val yOffset: Double) {
		TOP_LEFT(0.0, 0.0),
		LEFT_CENTER(0.0, 0.5),
		BOTTOM_LEFT(0.0, 1.0),
		TOP_CENTER(0.5, 0.0),
		CENTER(0.5, 0.5),
		BOTTOM_CENTER(0.5, 1.0),
		TOP_RIGHT(1.0, 0.0),
		RIGHT_CENTER(1.0, 0.5),
		BOTTOM_RIGHT(1.0, 1.0);

		companion object {
			fun at(xOffset: Double, yOffset: Double): Anchor? = entries.firstOrNull {
				it.xOffset == xOffset && it.yOffset == yOffset
			}
		}
	}
}
