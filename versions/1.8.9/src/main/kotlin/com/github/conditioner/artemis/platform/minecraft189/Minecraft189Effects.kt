package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.EffectIcon
import com.github.conditioner.artemis.platform.PotionEntry
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.StatCollector

internal object Minecraft189Effects {
	val active: List<PotionEntry>
		get() = Minecraft.getMinecraft().thePlayer?.activePotionEffects.orEmpty().mapNotNull { effect ->
			entry(
				effect.potionID,
				effect.duration,
				effect.amplifier and 255,
				effect.isAmbient,
				effect.isPotionDurationMax,
			)
		}

	val preview: List<PotionEntry>
		get() = listOf(Triple(1, 2400, 0), Triple(5, 900, 1), Triple(19, 160, 0))
			.mapNotNull { (id, ticks, amplifier) -> entry(id, ticks, amplifier, false, false) }

	fun icon(index: Int): EffectIcon = EffectIcon(
		"textures/gui/container/inventory.png",
		(index % 8 * 18).toDouble(), (198 + index / 8 * 18).toDouble(),
		18.0, 18.0, 256.0, 256.0,
	)

	private fun entry(id: Int, ticks: Int, amplifier: Int, ambient: Boolean, infinite: Boolean): PotionEntry? {
		val potion = Potion.potionTypes.getOrNull(id) ?: return null
		return PotionEntry(
			id,
			StatCollector.translateToLocal(potion.name),
			ticks,
			amplifier,
			if (potion.hasStatusIcon()) potion.statusIconIndex else null,
			potion.isBadEffect,
			ambient,
			infinite,
		)
	}
}
