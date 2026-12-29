package com.github.conditioner.artemis.mod.impl.legacyanimations

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import com.github.conditioner.artemis.ui.render.ModelTransform

class LegacyAnimationsMod : ConfigurableMod(), ModDescriptor by Companion {
	val oldBlockHit = settings.booleanAsInt("oldBlockHit", true, "Block Hitting / Eating")
	val firstPersonItems = settings.boolean("firstPersonItems", true, "First Person Items")
	val thirdPersonItems = settings.boolean("thirdPersonItems", true, "Third Person Items")
	val glint = settings.boolean("glint", true, "Enchantment Glint")
	val steadyHearts = settings.boolean("steadyHearts", true, "Health Flashing")
	val hurtShake = settings.boolean("hurtShake", true, "Hurt Camera Shake")
	val redArmor = settings.booleanAsInt("redArmor", false, "Red Armor on Damage")
	val useWhileDigging = settings.boolean("useWhileDigging", false, "Use Items While Digging")
	val smoothSneak = settings.boolean("smoothSneak", true, "Smooth Sneaking")
	val sneakSpeed =
		settings.double("sneakSpeed", 1.0, "Sneak Speed", 0.25..2.0, shownWhen = { smoothSneak.value })

	init {
		settings.group("Old Items")
	}

	val swords = settings.boolean("swords", true, "Swords")
	val bows = settings.boolean("bows", true, "Bows")
	val rods = settings.boolean("rods", true, "Fishing Rods")
	val food = settings.boolean("food", true, "Food")
	val potions = settings.boolean("potions", true, "Potions")
	val carpets = settings.boolean("carpets", false, "Carpets")

	private val sneakCamera = SneakCamera()

	init {
		instance = this
	}

	val shouldCombineTextures: Boolean
		get() = redArmor.value && enabled.value

	val drawsClassicGlint: Boolean
		get() = glint.value && enabled.value

	val hidesLostHearts: Boolean
		get() = steadyHearts.value && enabled.value

	val usesItemsWhileDigging: Boolean
		get() = useWhileDigging.value && enabled.value

	fun shouldSwingWhileUsing(
		item: HeldItem?,
		isUsingItem: Boolean,
		isAttacking: Boolean,
		isUsing: Boolean,
		targetsBlock: Boolean,
	): Boolean =
		item != null && swingsDuringUse(item) && isUsingItem && isAttacking && isUsing && targetsBlock

	fun shouldRestartSwing(
		isSwingInProgress: Boolean,
		swingProgress: Int,
		hasteAmplifier: Int?,
		fatigueAmplifier: Int?,
	): Boolean {
		val duration = when {
			hasteAmplifier != null -> 6 - (1 + hasteAmplifier)
			fatigueAmplifier != null -> 6 + (1 + fatigueAmplifier) * 2
			else -> 6
		}
		return !isSwingInProgress || swingProgress >= duration / 2 || swingProgress < 0
	}

	fun applyFirstPersonTransform(
		renderer: FirstPersonItemRenderer,
		item: HeldItem,
		equipProgress: Float,
		swingProgress: Float,
	) {
		if (!swingsDuringUse(item)) return renderer.transform(equipProgress, 0F)
		val staysRaised = item.use == HeldItemUse.BLOCK && swingProgress > VISIBLE_SWING
		renderer.transform(if (staysRaised) 0F else equipProgress, swingProgress)
	}

	fun poseFirstPerson(transform: ModelTransform, item: HeldItem): Boolean {
		if (!posesInFirstPerson(item)) return false
		ClassicItemPose.firstPerson(transform, item)
		return true
	}

	fun stretchBow(transform: ModelTransform, item: HeldItem, stretch: Float): Boolean {
		if (!posesInFirstPerson(item)) return false
		ClassicItemPose.stretchBow(transform, stretch)
		return true
	}

	fun posesInThirdPerson(item: HeldItem): Boolean = enabled.value && thirdPersonItems.value && item.sprite

	fun poseThirdPerson(transform: ModelTransform, item: HeldItem, blocking: Boolean) =
		ClassicItemPose.thirdPerson(transform, item, blocking)

	fun blockingArmYaw(vanilla: Float): Float = if (enabled.value && thirdPersonItems.value) 0F else vanilla

	fun hurtShakeAngle(vanilla: Float): Float =
		if (enabled.value && hurtShake.value) vanilla * HURT_SHAKE_PHASE else vanilla

	fun tickSneaking(sneaking: Boolean) = sneakCamera.tick(sneaking, sneakSpeed.value.toFloat())

	fun eyeHeight(vanilla: Float, sneaking: Boolean, partialTicks: Float): Float =
		if (enabled.value && smoothSneak.value) sneakCamera.eyeHeight(vanilla, sneaking, partialTicks) else vanilla

	private fun swingsDuringUse(item: HeldItem) = enabled.value && oldBlockHit.value && isIncluded(item)

	private fun posesInFirstPerson(item: HeldItem) =
		enabled.value && firstPersonItems.value && (item.sprite || item.thinBlock) && isIncluded(item)

	private fun isIncluded(item: HeldItem): Boolean = when {
		item.thinBlock -> carpets.value
		item.rod -> rods.value
		else -> when (item.use) {
			HeldItemUse.EAT -> food.value
			HeldItemUse.DRINK -> potions.value
			HeldItemUse.BLOCK -> swords.value
			HeldItemUse.BOW -> bows.value
			HeldItemUse.NONE -> true
		}
	}

	companion object : ModDescriptor {
		private const val VISIBLE_SWING = 0.01F
		private const val HURT_SHAKE_PHASE = 0.57F

		override val id = "OldAnimations"
		override val displayName = "Old Animations"
		override val description = "Items, block hitting, glint and camera as they looked in 1.7."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE)

		var instance: LegacyAnimationsMod? = null
			private set
	}
}
