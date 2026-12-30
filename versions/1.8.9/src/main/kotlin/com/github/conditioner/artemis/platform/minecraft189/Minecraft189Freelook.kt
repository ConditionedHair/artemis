package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.VanillaOverrides
import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.platform.GameCamera
import com.github.conditioner.artemis.platform.Perspective
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity

internal object Minecraft189Freelook : GameCamera {
	private const val DEGREES_PER_STEP = 0.15F

	private var turned: Entity? = null
	private var yaw = 0F
	private var previousYaw = 0F
	private var pitch = 0F
	private var previousPitch = 0F

	override val playerRotation: CameraRotation?
		get() {
			val client = Minecraft.getMinecraft()
			val player = client.thePlayer ?: return null
			return if (client.renderViewEntity === player) CameraRotation(player.rotationYaw, player.rotationPitch) else null
		}

	override var perspective: Perspective
		get() = Perspective.entries[Minecraft.getMinecraft().gameSettings.thirdPersonView]
		set(value) {
			val client = Minecraft.getMinecraft()
			val wasFirstPerson = perspective == Perspective.FIRST_PERSON
			val isFirstPerson = value == Perspective.FIRST_PERSON
			client.gameSettings.thirdPersonView = value.ordinal
			if (wasFirstPerson != isFirstPerson) {
				client.entityRenderer.loadEntityShader(if (isFirstPerson) client.renderViewEntity else null)
			}
			client.renderGlobal.setDisplayListEntitiesDirty()
		}

	fun turn(entity: Any, yaw: Float, pitch: Float): Boolean =
		entity === Minecraft.getMinecraft().thePlayer &&
			VanillaOverrides.turnCamera(yaw * DEGREES_PER_STEP, -pitch * DEGREES_PER_STEP)

	fun beginView() {
		val rotation = VanillaOverrides.cameraRotation ?: return
		val client = Minecraft.getMinecraft()
		val viewer = client.renderViewEntity ?: return
		if (viewer !== client.thePlayer) return
		turned = viewer
		yaw = viewer.rotationYaw
		previousYaw = viewer.prevRotationYaw
		pitch = viewer.rotationPitch
		previousPitch = viewer.prevRotationPitch
		viewer.rotationYaw = rotation.yaw
		viewer.prevRotationYaw = rotation.yaw
		viewer.rotationPitch = rotation.pitch
		viewer.prevRotationPitch = rotation.pitch
	}

	fun endView() {
		val viewer = turned ?: return
		turned = null
		viewer.rotationYaw = yaw
		viewer.prevRotationYaw = previousYaw
		viewer.rotationPitch = pitch
		viewer.prevRotationPitch = previousPitch
	}
}
