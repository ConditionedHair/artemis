package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft

object KeyBindingAccess {
    fun getInputMapping(
        key: Keybind,
        type: Class<out InputCodes.InputMapping>,
    ): InputCodes.InputMapping? =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            InputCodes.getInputMapping(
                Keybind.getKeybindCode(key),
                InputCodes.LwjglVersion.LWJGL2,
                type,
            )
        else null

    enum class Keybind(val type: Class<out InputCodes.InputMapping>) {
        FORWARD(InputCodes.KeyMapping::class.java),
        LEFT(InputCodes.KeyMapping::class.java),
        RIGHT(InputCodes.KeyMapping::class.java),
        BACK(InputCodes.KeyMapping::class.java),
        JUMP(InputCodes.KeyMapping::class.java);

        companion object {
            fun getKeybindCode(key: Keybind): Int {
                if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return -1
                val settings = Minecraft.getMinecraft().gameSettings
                return when (key) {
                    FORWARD -> settings.keyBindForward.keyCode
                    LEFT -> settings.keyBindLeft.keyCode
                    BACK -> settings.keyBindBack.keyCode
                    RIGHT -> settings.keyBindRight.keyCode
                    JUMP -> settings.keyBindJump.keyCode
                }
            }
        }
    }
}
