package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.ImageElement
import java.awt.Color

/** Selected observations and shared atlas rendering; never mutates live player effects. */
object PotionEffectAccess {
	internal fun activeEffects(): List<PotionEntry> = ArtemisClient.platform.observations.activeEffects

	internal fun dummyEffects(): List<PotionEntry> = ArtemisClient.platform.observations.previewEffects

	internal fun drawStatusIcon(group: ElementGroup, icon: Int, x: Double, y: Double, id: String) {
		val region = ArtemisClient.platform.observations.effectIcon(icon) ?: return
		group.addChild(
			ImageElement(
				id,
				region.texture,
				x,
				y,
				18.0,
				18.0,
				region.x,
				region.y,
				region.width,
				region.height,
				region.textureWidth,
				region.textureHeight,
				Color.WHITE,
			)
		)
	}
}
