package com.github.conditioner.artemis.platform.minecraft189.input

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.movement.ToggleMovementMod
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import net.minecraft.client.settings.GameSettings
import net.minecraft.util.MovementInputFromOptions

/** Vanilla movement accumulation with the mod's sprint and sneak toggles applied. */
open class Minecraft189MovementInput(private val gameSettings: GameSettings) :
    MovementInputFromOptions(gameSettings) {
    override fun updatePlayerMoveState() {
        val mod = ToggleMovementMod.instance!!
        moveStrafe = 0.0F
        moveForward = 0.0F
        if (
            ArtemisClient.version == GameVersion.ONE_EIGHT_NINE &&
                !Minecraft.getMinecraft().thePlayer.isSprinting &&
                mod.isSprintToggled &&
                mod.settings.getInt("togglesprint") == 1 &&
                mod.settings.getBoolean("enabled")
        ) {
            Minecraft.getMinecraft().thePlayer.isSprinting = true
        }
        if (gameSettings.keyBindForward.isKeyDown) moveForward++
        if (gameSettings.keyBindBack.isKeyDown) moveForward--
        if (gameSettings.keyBindLeft.isKeyDown) moveStrafe++
        if (gameSettings.keyBindRight.isKeyDown) moveStrafe--
        jump = gameSettings.keyBindJump.isKeyDown
        sneak =
            gameSettings.keyBindSneak.isKeyDown ||
                mod.isSneakToggled &&
                    mod.settings.getInt("togglesneak") == 1 &&
                    mod.settings.getBoolean("enabled")
        if (sneak) {
            moveStrafe = (moveStrafe * 0.3).toFloat()
            moveForward = (moveForward * 0.3).toFloat()
        }
    }
}
