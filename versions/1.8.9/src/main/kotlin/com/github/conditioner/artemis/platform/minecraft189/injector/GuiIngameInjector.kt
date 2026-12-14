package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.inject.At
import com.github.conditioner.artemis.injection.inject.Inject
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.perf.FramePhaseHooks
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType

/** Marks overlay timing and runs the legacy block-hit swing hook. */
@Hook("net/minecraft/client/gui/GuiIngame")
open class GuiIngameInjector : Injector() {
	companion object {
		@Inject(name = "renderGameOverlay", desc = "(F)V", at = At("HEAD"))
		@JvmStatic
		fun onOverlayStart() {
			updateBlockHitSwing()
			FramePhaseHooks.overlayStart()
		}

		@Inject(name = "renderGameOverlay", desc = "(F)V", at = At("RETURN"))
		@JvmStatic
		fun onOverlayEnd() {
			FramePhaseHooks.overlayEnd()
		}

		/** Preserves the original option-only gate, independent of the mod's enabled setting. */
		@JvmStatic
		fun updateBlockHitSwing() {
			val mod = LegacyAnimationsMod.instance ?: return
			val client = Minecraft.getMinecraft()
			val player = client.thePlayer ?: return
			if (
				mod.shouldSwingWhileUsing(
					player.heldItem != null,
					player.itemInUseCount > 0,
					client.gameSettings.keyBindAttack.isKeyDown,
					client.gameSettings.keyBindUseItem.isKeyDown,
					client.objectMouseOver?.typeOfHit == MovingObjectType.BLOCK,
				)
			)
				restartSwingIfReady()
		}

		private fun restartSwingIfReady() {
			val mod = LegacyAnimationsMod.instance ?: return
			val player = Minecraft.getMinecraft().thePlayer ?: return
			if (
				mod.shouldRestartSwing(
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
}
