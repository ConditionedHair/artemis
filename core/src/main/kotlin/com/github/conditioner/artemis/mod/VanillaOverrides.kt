package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.capes.CapesMod
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsInput
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import com.github.conditioner.artemis.ui.render.ModelTransform

object VanillaOverrides {
	val chatTextShadow: Boolean
		get() = OptimizationsMod.instance?.shouldDrawTextShadow ?: true

	val chatBackgroundScalar: Int
		get() = OptimizationsMod.instance?.chatBackgroundScalar ?: 1

	val combinesArmorTextures: Boolean
		get() = LegacyAnimationsMod.instance?.shouldCombineTextures ?: false

	val cachesHud: Boolean
		get() = OptimizationsMod.instance?.hudCachingActive ?: false

	fun capeTexture(playerName: String?): Any? = CapesMod.cape(playerName)?.texture

	fun fieldOfView(base: Float, previous: Float, current: Float, partialTicks: Float, sprinting: Boolean): Float =
		FieldOfViewMod.instance?.calculateFov(base, previous, current, partialTicks, sprinting)
			?: FieldOfViewMod.interpolateFov(base, previous, current, partialTicks)

	fun transformHeldItem(renderer: FirstPersonItemRenderer, equipProgress: Float, swingProgress: Float) =
		LegacyAnimationsMod.instance?.applyFirstPersonTransform(renderer, equipProgress, swingProgress)
			?: renderer.transform(equipProgress, 0.0F)

	fun transformDroppedItem(
		transform: ModelTransform,
		x: Double,
		y: Double,
		z: Double,
		groundScaleY: Float,
		bobOffset: Float,
		onGround: Boolean,
		motionX: Double,
		motionY: Double,
	): Boolean {
		val mod = ItemPhysicsMod.instance ?: return false
		return mod.render(transform, ItemPhysicsInput(x, y, z, groundScaleY, bobOffset, onGround, motionX, motionY))
	}

	fun swingsWhileUsing(
		hasHeldItem: Boolean,
		isUsingItem: Boolean,
		isAttacking: Boolean,
		isUsing: Boolean,
		targetsBlock: Boolean,
	): Boolean =
		LegacyAnimationsMod.instance
			?.shouldSwingWhileUsing(hasHeldItem, isUsingItem, isAttacking, isUsing, targetsBlock) ?: false

	fun restartsSwing(
		isSwingInProgress: Boolean,
		swingProgress: Int,
		hasteAmplifier: Int?,
		fatigueAmplifier: Int?,
	): Boolean =
		LegacyAnimationsMod.instance
			?.shouldRestartSwing(isSwingInProgress, swingProgress, hasteAmplifier, fatigueAmplifier) ?: false
}
