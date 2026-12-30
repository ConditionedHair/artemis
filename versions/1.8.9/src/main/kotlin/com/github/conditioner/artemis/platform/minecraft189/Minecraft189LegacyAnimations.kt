package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.VanillaOverrides
import com.github.conditioner.artemis.mod.impl.legacyanimations.HeldItem
import com.github.conditioner.artemis.mod.impl.legacyanimations.HeldItemUse
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import net.minecraft.block.Block
import net.minecraft.block.BlockCarpet
import net.minecraft.block.BlockSnow
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.EntityPlayerSP
import net.minecraft.client.multiplayer.PlayerControllerMP
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.ItemRenderer
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.init.Items
import net.minecraft.item.EnumAction
import net.minecraft.item.ItemAppleGold
import net.minecraft.item.ItemEgg
import net.minecraft.item.ItemEnderEye
import net.minecraft.item.ItemEnderPearl
import net.minecraft.item.ItemExpBottle
import net.minecraft.item.ItemFishingRod
import net.minecraft.item.ItemSnowball
import net.minecraft.item.ItemStack
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType

internal object Minecraft189LegacyAnimations {
	private const val MODEL_SNEAK_OFFSET = 0.2F
	private const val LAYER_SNEAK_OFFSET = 0.203125F

	private val castRod by lazy(LazyThreadSafetyMode.NONE) { ItemStack(Items.stick) }

	fun tick() {
		val client = Minecraft.getMinecraft()
		val player = client.thePlayer ?: return
		VanillaOverrides.tickSneaking(player.isSneaking)
		if (client.isGamePaused || client.currentScreen != null) return
		if (
			VanillaOverrides.swingsWhileUsing(
				player.heldItem?.let(::describe),
				player.itemInUseCount > 0,
				client.gameSettings.keyBindAttack.isKeyDown,
				client.gameSettings.keyBindUseItem.isKeyDown,
				client.objectMouseOver?.typeOfHit == MovingObjectType.BLOCK,
			)
		)
			restartSwingIfReady(player)
	}

	fun transformFirstPerson(renderer: FirstPersonItemRenderer, stack: ItemStack, equipProgress: Float, swingProgress: Float) =
		VanillaOverrides.transformHeldItem(renderer, describe(stack), equipProgress, swingProgress)

	fun renderFirstPerson(renderer: ItemRenderer, holder: EntityLivingBase, stack: ItemStack, vanilla: TransformType) {
		val posed = VanillaOverrides.poseFirstPersonItem(Minecraft189ModelTransform, describe(stack))
		renderer.renderItem(holder, stack, if (posed) TransformType.NONE else vanilla)
	}

	fun stretchBow(stack: ItemStack, x: Float, y: Float, stretch: Float) {
		if (!VanillaOverrides.stretchBow(Minecraft189ModelTransform, describe(stack), stretch))
			GlStateManager.scale(x, y, stretch)
	}

	fun alignWithSneakingArm(holder: EntityLivingBase) {
		if (holder.isSneaking && posesInThirdPerson(holder)) GlStateManager.translate(0F, MODEL_SNEAK_OFFSET, 0F)
	}

	fun renderThirdPerson(renderer: ItemRenderer, holder: EntityLivingBase, stack: ItemStack, vanilla: TransformType) {
		if (!posesInThirdPerson(holder)) return renderer.renderItem(holder, stack, vanilla)
		if (holder.isSneaking) GlStateManager.translate(0F, -LAYER_SNEAK_OFFSET, 0F)
		val shown = if (holder is EntityPlayer && holder.fishEntity != null) castRod else stack
		val blocking = holder is EntityPlayer && holder.isBlocking
		VanillaOverrides.poseThirdPersonItem(Minecraft189ModelTransform, describe(shown), blocking)
		renderer.renderItem(holder, shown, TransformType.NONE)
	}

	fun eyeHeight(viewer: Entity, partialTicks: Float): Float {
		val vanilla = viewer.eyeHeight
		if (viewer !is EntityPlayerSP || viewer.isPlayerSleeping) return vanilla
		return VanillaOverrides.cameraEyeHeight(vanilla, viewer.isSneaking, partialTicks)
	}

	fun blocksItemUse(controller: PlayerControllerMP): Boolean {
		if (!controller.isHittingBlock) return false
		val player = Minecraft.getMinecraft().thePlayer
		val stack = player.heldItem
		if (!VanillaOverrides.usesItemsWhileDigging || stack == null || !canUse(player, stack)) return true
		controller.resetBlockRemoving()
		return false
	}

	private fun posesInThirdPerson(holder: EntityLivingBase): Boolean =
		holder !is EntityArmorStand && holder.heldItem?.let { VanillaOverrides.posesThirdPersonItem(describe(it)) } == true

	private fun describe(stack: ItemStack): HeldItem {
		val item = stack.item
		val block = Block.getBlockFromItem(item)
		return HeldItem(
			use =
				when (stack.itemUseAction) {
					EnumAction.EAT -> HeldItemUse.EAT
					EnumAction.DRINK -> HeldItemUse.DRINK
					EnumAction.BLOCK -> HeldItemUse.BLOCK
					EnumAction.BOW -> HeldItemUse.BOW
					else -> HeldItemUse.NONE
				},
			sprite = !Minecraft.getMinecraft().renderItem.shouldRenderItemIn3D(stack),
			tool = item.isFull3D,
			rod = item.shouldRotateAroundWhenRendering(),
			thinBlock = block is BlockCarpet || block is BlockSnow,
		)
	}

	private fun canUse(player: EntityPlayer, stack: ItemStack): Boolean {
		val item = stack.item
		return when (stack.itemUseAction) {
			EnumAction.EAT -> player.canEat(item is ItemAppleGold)
			EnumAction.BOW -> player.capabilities.isCreativeMode || player.inventory.hasItem(Items.arrow)
			EnumAction.DRINK, EnumAction.BLOCK -> true
			else ->
				item is ItemEnderPearl || item is ItemEnderEye || item is ItemSnowball || item is ItemEgg ||
					item is ItemExpBottle || item is ItemFishingRod
		}
	}

	private fun restartSwingIfReady(player: EntityPlayerSP) {
		if (
			VanillaOverrides.restartsSwing(
				player.isSwingInProgress,
				player.swingProgressInt,
				player.getActivePotionEffect(Potion.digSpeed)?.amplifier,
				player.getActivePotionEffect(Potion.digSlowdown)?.amplifier,
			)
		) {
			player.swingProgressInt = -1
			player.isSwingInProgress = true
		}
	}
}
