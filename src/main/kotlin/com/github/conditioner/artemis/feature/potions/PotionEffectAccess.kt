package com.github.conditioner.artemis.feature.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.ImageElement
import java.awt.Color
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.StatCollector

/** Minecraft boundary: copy live effects into values before filtering, measuring or rendering. */
object PotionEffectAccess {
    internal fun activeEffects(): List<PotionEntry> {
        if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return emptyList()
        val player = Minecraft.getMinecraft().thePlayer ?: return emptyList()
        return player.activePotionEffects.mapNotNull { effect ->
            val potion = Potion.potionTypes.getOrNull(effect.potionID) ?: return@mapNotNull null
            PotionEntry(
                effect.potionID,
                StatCollector.translateToLocal(potion.name),
                effect.duration,
                effect.amplifier and 255,
                if (potion.hasStatusIcon()) potion.statusIconIndex else null,
                potion.isBadEffect,
                effect.isAmbient,
                effect.isPotionDurationMax,
            )
        }
    }

    internal fun dummyEffects(): List<PotionEntry> =
        listOf(Triple(1, 2400, 0), Triple(5, 900, 1), Triple(19, 160, 0)).mapNotNull {
            (id, ticks, amplifier) ->
            val potion = Potion.potionTypes.getOrNull(id) ?: return@mapNotNull null
            PotionEntry(
                id,
                StatCollector.translateToLocal(potion.name),
                ticks,
                amplifier,
                if (potion.hasStatusIcon()) potion.statusIconIndex else null,
                potion.isBadEffect,
            )
        }

    internal fun drawStatusIcon(group: ElementGroup, icon: Int, x: Double, y: Double, id: String) {
        group.addChild(
            ImageElement(
                id,
                "textures/gui/container/inventory.png",
                x,
                y,
                18.0,
                18.0,
                (icon % 8 * 18).toDouble(),
                (198 + icon / 8 * 18).toDouble(),
                18.0,
                18.0,
                256.0,
                256.0,
                Color.WHITE,
            )
        )
    }
}
