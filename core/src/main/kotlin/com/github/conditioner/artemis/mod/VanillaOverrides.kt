package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.freelook.FreelookMod
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsInput
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.legacyanimations.HeldItem
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.chat.ChatMod
import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import com.github.conditioner.artemis.ui.render.ModelTransform

object VanillaOverrides {
	val chatTextShadow: Boolean
		get() = ChatMod.instance?.shouldDrawTextShadow ?: true

	val chatBackgroundScalar: Int
		get() = ChatMod.instance?.chatBackgroundScalar ?: 1

	val combinesArmorTextures: Boolean
		get() = LegacyAnimationsMod.instance?.shouldCombineTextures ?: false

	val cameraRotation: CameraRotation?
		get() = FreelookMod.instance?.rotation

	val cameraDistanceScale: Double
		get() = FreelookMod.instance?.distanceScale ?: 1.0

	fun turnCamera(yaw: Float, pitch: Float): Boolean = FreelookMod.instance?.turn(yaw, pitch) ?: false

	fun fieldOfView(base: Float, previous: Float, current: Float, partialTicks: Float, sprinting: Boolean): Float =
		FieldOfViewMod.instance?.calculateFov(base, previous, current, partialTicks, sprinting)
			?: FieldOfViewMod.interpolateFov(base, previous, current, partialTicks)

	val drawsClassicGlint: Boolean
		get() = LegacyAnimationsMod.instance?.drawsClassicGlint ?: false

	val usesItemsWhileDigging: Boolean
		get() = LegacyAnimationsMod.instance?.usesItemsWhileDigging ?: false

	fun transformHeldItem(
		renderer: FirstPersonItemRenderer,
		item: HeldItem,
		equipProgress: Float,
		swingProgress: Float,
	) =
		LegacyAnimationsMod.instance?.applyFirstPersonTransform(renderer, item, equipProgress, swingProgress)
			?: renderer.transform(equipProgress, 0.0F)

	fun poseFirstPersonItem(transform: ModelTransform, item: HeldItem): Boolean =
		LegacyAnimationsMod.instance?.poseFirstPerson(transform, item) ?: false

	fun stretchBow(transform: ModelTransform, item: HeldItem, stretch: Float): Boolean =
		LegacyAnimationsMod.instance?.stretchBow(transform, item, stretch) ?: false

	fun posesThirdPersonItem(item: HeldItem): Boolean =
		LegacyAnimationsMod.instance?.posesInThirdPerson(item) ?: false

	fun poseThirdPersonItem(transform: ModelTransform, item: HeldItem, blocking: Boolean) {
		LegacyAnimationsMod.instance?.poseThirdPerson(transform, item, blocking)
	}

	fun blockingArmYaw(vanilla: Float): Float =
		LegacyAnimationsMod.instance?.blockingArmYaw(vanilla) ?: vanilla

	fun hurtShakeAngle(vanilla: Float): Float =
		LegacyAnimationsMod.instance?.hurtShakeAngle(vanilla) ?: vanilla

	fun flashingHealth(vanilla: Int): Int =
		if (LegacyAnimationsMod.instance?.hidesLostHearts == true) 0 else vanilla

	fun tickSneaking(sneaking: Boolean) {
		LegacyAnimationsMod.instance?.tickSneaking(sneaking)
	}

	fun cameraEyeHeight(vanilla: Float, sneaking: Boolean, partialTicks: Float): Float =
		LegacyAnimationsMod.instance?.eyeHeight(vanilla, sneaking, partialTicks) ?: vanilla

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
		item: HeldItem?,
		isUsingItem: Boolean,
		isAttacking: Boolean,
		isUsing: Boolean,
		targetsBlock: Boolean,
	): Boolean =
		LegacyAnimationsMod.instance
			?.shouldSwingWhileUsing(item, isUsingItem, isAttacking, isUsing, targetsBlock) ?: false

	fun restartsSwing(
		isSwingInProgress: Boolean,
		swingProgress: Int,
		hasteAmplifier: Int?,
		fatigueAmplifier: Int?,
	): Boolean =
		LegacyAnimationsMod.instance
			?.shouldRestartSwing(isSwingInProgress, swingProgress, hasteAmplifier, fatigueAmplifier) ?: false
}
