package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.perf.FramePhaseHooks
import net.minecraft.client.Minecraft
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition.MovingObjectType
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Marks overlay timing and runs the legacy block-hit swing hook. */
@Hook("net/minecraft/client/gui/GuiIngame")
open class GuiIngameTransformer : ClassTransformer() {
	companion object {
		private val owner = Type.getInternalName(FramePhaseHooks::class.java)

		@Patch(name = "renderGameOverlay", desc = "(F)V")
		@JvmStatic
		fun patchOverlay(method: MethodNode) {
			val first = method.instructions.first
			val swingOwner = Type.getInternalName(GuiIngameTransformer::class.java)
			if (first is MethodInsnNode && first.owner == swingOwner && first.name == "updateBlockHitSwing") return
			method.instructions.insert(hook("overlayStart"))
			method.instructions.insert(MethodInsnNode(INVOKESTATIC, swingOwner, "updateBlockHitSwing", "()V", false))
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach { exit ->
				if (!isMark(exit.previous, "overlayEnd")) method.instructions.insertBefore(exit, hook("overlayEnd"))
			}
		}

		private fun hook(name: String) =
			MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, "()V", false)

		private fun isMark(instruction: AbstractInsnNode?, name: String) =
			instruction is MethodInsnNode &&
				instruction.opcode == Opcodes.INVOKESTATIC &&
				instruction.owner == owner &&
				instruction.name == name &&
				instruction.desc == "()V"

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
