package com.github.conditioner.artemis.feature.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.ImageElement
import java.awt.Color
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.potion.Potion
import net.minecraft.potion.PotionEffect
import net.minecraft.util.StatCollector

object PotionEffectAccess {
    val clientPlayer: Any?
        get() =
            if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
                Minecraft.getMinecraft().thePlayer
            else null

    fun getActivePotionEffects(entity: Any?): List<Any>? =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            (entity as EntityLivingBase).activePotionEffects.toList()
        else null

    fun getPotionNameAmplifier(effect: Any?): String {
        var name: String? = null
        var amplifier = 0
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) {
            val potion = effect as PotionEffect
            name = StatCollector.translateToLocal(Potion.potionTypes[potion.potionID].name)
            amplifier = potion.amplifier
        }
        val suffix =
            when (amplifier) {
                0 -> "I"
                1 -> "II"
                2 -> "III"
                else -> ""
            }
        return "$name $suffix"
    }

    fun getDurationString(effect: Any?): String? =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            Potion.getDurationString(effect as PotionEffect)
        else null

    fun drawStatusIcon(group: ElementGroup, effect: Any?, x: Double, y: Double) {
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) {
            val icon = Potion.potionTypes[(effect as PotionEffect).potionID].statusIconIndex
            group.addChild(
                ImageElement(
                    "image",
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

    fun newPotion(id: Int, duration: Int, amplifier: Int): Any? =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            PotionEffect(id, duration, amplifier)
        else null
}
