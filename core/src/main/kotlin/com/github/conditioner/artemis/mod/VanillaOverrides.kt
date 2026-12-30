package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.potions.PotionsHud
import com.github.conditioner.artemis.mod.impl.chat.ChatMod
import com.github.conditioner.artemis.mod.impl.fovmodifier.FovModifierMod
import com.github.conditioner.artemis.mod.impl.freelook.FreelookMod
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsInput
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.oldanimations.HeldItem
import com.github.conditioner.artemis.mod.impl.oldanimations.OldAnimationsMod
import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import com.github.conditioner.artemis.ui.render.ModelTransform

object VanillaOverrides {
	val chatTextShadow: Boolean
		get() = ChatMod.instance?.shouldDrawTextShadow ?: true

	val chatBackgroundScalar: Int
		get() = ChatMod.instance?.chatBackgroundScalar ?: 1

	val combinesArmorTextures: Boolean
		get() = OldAnimationsMod.instance?.shouldCombineTextures ?: false

	val cameraRotation: CameraRotation?
		get() = FreelookMod.instance?.rotation

	val cameraDistanceScale: Double
		get() = FreelookMod.instance?.distanceScale ?: 1.0

	val hidesEffectIcons: Boolean
		get() = PotionsHud.instance?.hidesVanillaIcons ?: false

	fun turnCamera(yaw: Float, pitch: Float): Boolean = FreelookMod.instance?.turn(yaw, pitch) ?: false

	fun fieldOfView(base: Float, previous: Float, current: Float, partialTicks: Float, sprinting: Boolean): Float =
		FovModifierMod.instance?.calculateFov(base, previous, current, partialTicks, sprinting)
			?: FovModifierMod.interpolateFov(base, previous, current, partialTicks)

	val drawsClassicGlint: Boolean
		get() = OldAnimationsMod.instance?.drawsClassicGlint ?: false

	val usesItemsWhileDigging: Boolean
		get() = OldAnimationsMod.instance?.usesItemsWhileDigging ?: false

	fun transformHeldItem(
		renderer: FirstPersonItemRenderer,
		item: HeldItem,
		equipProgress: Float,
		swingProgress: Float,
	) =
		OldAnimationsMod.instance?.applyFirstPersonTransform(renderer, item, equipProgress, swingProgress)
			?: renderer.transform(equipProgress, 0.0F)

	fun poseFirstPersonItem(transform: ModelTransform, item: HeldItem): Boolean =
		OldAnimationsMod.instance?.poseFirstPerson(transform, item) ?: false

	fun stretchBow(transform: ModelTransform, item: HeldItem, stretch: Float): Boolean =
		OldAnimationsMod.instance?.stretchBow(transform, item, stretch) ?: false

	fun posesThirdPersonItem(item: HeldItem): Boolean =
		OldAnimationsMod.instance?.posesInThirdPerson(item) ?: false

	fun poseThirdPersonItem(transform: ModelTransform, item: HeldItem, blocking: Boolean) {
		OldAnimationsMod.instance?.poseThirdPerson(transform, item, blocking)
	}

	fun blockingArmYaw(vanilla: Float): Float =
		OldAnimationsMod.instance?.blockingArmYaw(vanilla) ?: vanilla

	fun hurtShakeAngle(vanilla: Float): Float =
		OldAnimationsMod.instance?.hurtShakeAngle(vanilla) ?: vanilla

	fun flashingHealth(vanilla: Int): Int =
		if (OldAnimationsMod.instance?.hidesLostHearts == true) 0 else vanilla

	fun tickSneaking(sneaking: Boolean) {
		OldAnimationsMod.instance?.tickSneaking(sneaking)
	}

	fun cameraEyeHeight(vanilla: Float, sneaking: Boolean, partialTicks: Float): Float =
		OldAnimationsMod.instance?.eyeHeight(vanilla, sneaking, partialTicks) ?: vanilla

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
		OldAnimationsMod.instance
			?.shouldSwingWhileUsing(item, isUsingItem, isAttacking, isUsing, targetsBlock) ?: false

	fun restartsSwing(
		isSwingInProgress: Boolean,
		swingProgress: Int,
		hasteAmplifier: Int?,
		fatigueAmplifier: Int?,
	): Boolean =
		OldAnimationsMod.instance
			?.shouldRestartSwing(isSwingInProgress, swingProgress, hasteAmplifier, fatigueAmplifier) ?: false
}
