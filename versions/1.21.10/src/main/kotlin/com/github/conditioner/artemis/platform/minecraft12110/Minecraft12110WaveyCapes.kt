package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeMotion
import com.github.conditioner.artemis.mod.impl.waveycapes.WaveyCapesMod
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.world.entity.Avatar

internal object Minecraft12110WaveyCapes {
	private const val CROUCH_LEAN = 0.5f
	private const val PRONE_LEAN = 90f

	private val pose = PoseStack()

	fun extract(avatar: Avatar, state: AvatarRenderState, partialTicks: Float) {
		val visible = state.showCape && !state.isInvisible && state.skin.cape() != null
		val shape =
			if (visible) {
				val self = avatar === Minecraft.getInstance().player
				WaveyCapesMod.shape(avatar, self, state.distanceToCameraSq, avatar.tickCount, partialTicks) { motion(avatar) }
			} else null
		(state as CapeShapeHolder).`artemis$holdCapeShape`(shape)
	}

	fun prepare(cape: ModelPart, state: AvatarRenderState) {
		val shape = (state as CapeShapeHolder).`artemis$capeShape`()
		var replaced = false
		cape.visit(pose) { _, _, _, cube ->
			if (cube is CapeCube) {
				cube.shape = shape
				replaced = shape != null
			}
		}
		if (replaced) cape.setRotation(0f, 0f, 0f)
	}

	private fun motion(avatar: Avatar) =
		CapeMotion(
			x = avatar.x - avatar.xo,
			y = avatar.y - avatar.yo,
			z = avatar.z - avatar.zo,
			bodyYaw = avatar.yBodyRot,
			bodyLean = lean(avatar),
			inWater = avatar.isInWater,
		)

	private fun lean(avatar: Avatar): Float {
		if (avatar.isCrouching) return CROUCH_LEAN
		val prone = if (avatar.isInWater) PRONE_LEAN + avatar.xRot else PRONE_LEAN
		return Math.toRadians((avatar.getSwimAmount(1f) * prone).toDouble()).toFloat()
	}
}
