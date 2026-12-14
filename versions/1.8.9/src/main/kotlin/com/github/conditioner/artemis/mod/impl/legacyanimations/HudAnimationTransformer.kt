package com.github.conditioner.artemis.mod.impl.legacyanimations

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Adds the legacy block-hit swing check before each HUD render. */
@Hook("net/minecraft/client/gui/GuiIngame")
open class HudAnimationTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "renderGameOverlay", desc = "(F)V")
		fun patchGameOverlay(method: MethodNode) {
			method.instructions.insert(
				MethodInsnNode(
					INVOKESTATIC,
					Type.getInternalName(HudAnimationTransformer::class.java),
					"updateBlockHitSwing",
					"()V",
					false,
				)
			)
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
