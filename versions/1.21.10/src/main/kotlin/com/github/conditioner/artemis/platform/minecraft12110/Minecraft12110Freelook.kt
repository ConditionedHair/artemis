package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.VanillaOverrides
import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.platform.GameCamera
import com.github.conditioner.artemis.platform.Perspective
import net.minecraft.client.CameraType
import net.minecraft.client.Minecraft

internal object Minecraft12110Freelook : GameCamera {
	private const val DEGREES_PER_STEP = 0.15F

	override val playerRotation: CameraRotation?
		get() {
			val client = Minecraft.getInstance()
			val player = client.player ?: return null
			return if (client.cameraEntity === player) CameraRotation(player.yRot, player.xRot) else null
		}

	override var perspective: Perspective
		get() = when (Minecraft.getInstance().options.cameraType) {
			CameraType.FIRST_PERSON -> Perspective.FIRST_PERSON
			CameraType.THIRD_PERSON_BACK -> Perspective.BEHIND
			CameraType.THIRD_PERSON_FRONT -> Perspective.FRONT
		}
		set(value) {
			val client = Minecraft.getInstance()
			val previous = client.options.cameraType
			val next = when (value) {
				Perspective.FIRST_PERSON -> CameraType.FIRST_PERSON
				Perspective.BEHIND -> CameraType.THIRD_PERSON_BACK
				Perspective.FRONT -> CameraType.THIRD_PERSON_FRONT
			}
			client.options.cameraType = next
			if (previous.isFirstPerson != next.isFirstPerson) {
				client.gameRenderer.checkEntityPostEffect(if (next.isFirstPerson) client.cameraEntity else null)
			}
			client.levelRenderer.needsUpdate()
		}

	fun turn(entity: Any, yaw: Double, pitch: Double): Boolean =
		entity === Minecraft.getInstance().player &&
			VanillaOverrides.turnCamera(yaw.toFloat() * DEGREES_PER_STEP, pitch.toFloat() * DEGREES_PER_STEP)

	fun yaw(viewer: Any?, vanilla: Float): Float = rotation(viewer)?.yaw ?: vanilla

	fun pitch(viewer: Any?, vanilla: Float): Float = rotation(viewer)?.pitch ?: vanilla

	private fun rotation(viewer: Any?): CameraRotation? =
		VanillaOverrides.cameraRotation?.takeIf { viewer != null && viewer === Minecraft.getInstance().player }
}
