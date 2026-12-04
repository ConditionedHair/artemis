package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.feature.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Adds the legacy block-hit swing check before each HUD render. */
@Hook("avo")
open class HudAnimationTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "a", desc = "(F)V")
        fun patchGameOverlay(method: MethodNode) {
            method.instructions.insert(
                MethodInsnNode(
                    INVOKESTATIC,
                    HudAnimationTransformer::class.java.name.replace('.', '/'),
                    "updateBlockHitSwing",
                    "()V",
                    false,
                )
            )
        }

        /** Preserves the original option-only gate, independent of the mod's enabled setting. */
        @JvmStatic
        fun updateBlockHitSwing() {
            val client = Minecraft.getMinecraft()
            if (
                client.thePlayer.heldItem != null &&
                    LegacyAnimationsMod.instance!!.settings.getInt("oldblockhit") == 1
            )
                attemptBlockHitSwing()
        }

        private fun attemptBlockHitSwing() {
            val client = Minecraft.getMinecraft()
            if (client.thePlayer.itemInUseCount > 0) {
                val attackingAndUsing =
                    client.gameSettings.keyBindAttack.isKeyDown &&
                        client.gameSettings.keyBindUseItem.isKeyDown
                if (
                    attackingAndUsing &&
                        client.objectMouseOver != null &&
                        client.objectMouseOver.typeOfHit == MovingObjectType.BLOCK
                )
                    restartSwingIfReady()
            }
        }

        private fun restartSwingIfReady() {
            val player = Minecraft.getMinecraft().thePlayer
            val swingDuration =
                if (player.isPotionActive(Potion.digSpeed)) {
                    6 - (1 + player.getActivePotionEffect(Potion.digSpeed).amplifier)
                } else if (player.isPotionActive(Potion.digSlowdown)) {
                    6 + (1 + player.getActivePotionEffect(Potion.digSlowdown).amplifier) * 2
                } else 6
            if (
                !player.isSwingInProgress ||
                    player.swingProgressInt >= swingDuration / 2 ||
                    player.swingProgressInt < 0
            ) {
                player.swingProgressInt = -1
                player.isSwingInProgress = true
            }
        }
    }
}
