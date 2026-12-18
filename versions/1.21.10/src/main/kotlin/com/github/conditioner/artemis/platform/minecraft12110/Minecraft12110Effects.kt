package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.potions.PotionEntry
import com.github.conditioner.artemis.platform.EffectIcon
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffects

internal data class GuiSprite(val location: ResourceLocation)

internal object Minecraft12110Effects {
	const val SPRITE_PREFIX = "sprite:"

	val active: List<PotionEntry>
		get() = Minecraft.getInstance().player?.activeEffects.orEmpty().map { effect ->
			entry(effect.effect, effect.duration, effect.amplifier, effect.showIcon(), effect.isAmbient, effect.isInfiniteDuration)
		}

	val preview: List<PotionEntry>
		get() = listOf(Triple(MobEffects.SPEED, 2400, 0), Triple(MobEffects.STRENGTH, 900, 1), Triple(MobEffects.POISON, 160, 0))
			.map { (effect, ticks, amplifier) -> entry(effect, ticks, amplifier, true, false, false) }

	fun icon(index: Int): EffectIcon? {
		val effect = BuiltInRegistries.MOB_EFFECT.get(index).orElse(null) ?: return null
		return EffectIcon(SPRITE_PREFIX + Gui.getMobEffectSprite(effect), 0.0, 0.0, 18.0, 18.0, 18.0, 18.0)
	}

	private fun entry(
		effect: Holder<MobEffect>,
		ticks: Int,
		amplifier: Int,
		showIcon: Boolean,
		ambient: Boolean,
		infinite: Boolean,
	): PotionEntry {
		val id = BuiltInRegistries.MOB_EFFECT.getId(effect.value())
		return PotionEntry(
			id,
			effect.value().displayName.string,
			ticks,
			amplifier and 255,
			id.takeIf { showIcon },
			effect.value().category == MobEffectCategory.HARMFUL,
			ambient,
			infinite,
		)
	}
}
