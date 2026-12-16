package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import net.minecraft.client.Minecraft
import net.minecraft.client.input.MouseButtonInfo
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/MouseHandler")
internal object MouseHandlerInjector : Injector() {
	@Modify("onButton", "(JLnet/minecraft/client/input/MouseButtonInfo;I)V")
	fun patchOnButton(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(LLOAD, 1))
			add(VarInsnNode(ALOAD, 3))
			add(VarInsnNode(ILOAD, 4))
			add(callback("mouseButton", "(JLjava/lang/Object;I)V"))
		})
	}

	/** Reads the deltas vanilla is about to consume. Field names are the runtime (obfuscated) ones. */
	@Modify("turnPlayer", "(D)V")
	fun patchTurnPlayer(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, "gaa", "r", "D"))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, "gaa", "s", "D"))
			add(callback("turnPlayer", "(DD)V"))
		})
	}

	/** onButton HEAD, in and out of screens, like the 1.8.9 queue observer. */
	@JvmStatic
	fun mouseButton(window: Long, info: Any, action: Int) {
		if (window == Minecraft.getInstance().window.handle()) {
			Minecraft12110Input.buttonPressed((info as MouseButtonInfo).button(), action)
		}
	}

	@JvmStatic
	fun turnPlayer(deltaX: Double, deltaY: Double) = Minecraft12110Input.recordMotion(deltaX, deltaY)
}
