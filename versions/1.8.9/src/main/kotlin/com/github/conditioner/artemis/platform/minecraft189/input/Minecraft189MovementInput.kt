package com.github.conditioner.artemis.platform.minecraft189.input

import com.github.conditioner.artemis.platform.MovementPolicy
import net.minecraft.client.Minecraft
import net.minecraft.client.settings.GameSettings
import net.minecraft.util.MovementInputFromOptions

/** Vanilla movement accumulation with the mod's sprint and sneak toggles applied. */
open class Minecraft189MovementInput(private val gameSettings: GameSettings) :
	MovementInputFromOptions(gameSettings) {
	var policy: MovementPolicy? = null

	override fun updatePlayerMoveState() {
		moveStrafe = 0.0F
		moveForward = 0.0F
		val player = Minecraft.getMinecraft()?.thePlayer
		if (player != null && !player.isSprinting && policy?.sprint == true) player.isSprinting = true
		if (gameSettings.keyBindForward.isKeyDown) moveForward++
		if (gameSettings.keyBindBack.isKeyDown) moveForward--
		if (gameSettings.keyBindLeft.isKeyDown) moveStrafe++
		if (gameSettings.keyBindRight.isKeyDown) moveStrafe--
		jump = gameSettings.keyBindJump.isKeyDown
		sneak = gameSettings.keyBindSneak.isKeyDown || policy?.sneak == true
		if (sneak) {
			moveStrafe = (moveStrafe * 0.3).toFloat()
			moveForward = (moveForward * 0.3).toFloat()
		}
	}
}
