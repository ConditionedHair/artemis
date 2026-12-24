package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import net.minecraft.client.Minecraft
import net.minecraft.client.input.MouseButtonInfo
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/MouseHandler")
internal object MouseHandlerInjector : Injector() {
	private const val MOUSE_HANDLER = "net/minecraft/client/MouseHandler"

	@Modify("turnPlayer", "(D)V")
	fun patchTurnPlayer(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, hookSymbols[MOUSE_HANDLER], hookSymbols.field(MOUSE_HANDLER, "accumulatedDX"), "D"))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, hookSymbols[MOUSE_HANDLER], hookSymbols.field(MOUSE_HANDLER, "accumulatedDY"), "D"))
			add(callback("turnPlayer", "(DD)V"))
		})
	}

	@JvmStatic
	@Inject("onButton", "(JLnet/minecraft/client/input/MouseButtonInfo;I)V", At("HEAD"))
	fun mouseButton(handler: Any, window: Long, info: Any, action: Int) {
		if (window == Minecraft.getInstance().window.handle()) {
			Minecraft12110Input.buttonPressed((info as MouseButtonInfo).button(), action)
		}
	}

	@JvmStatic
	fun turnPlayer(deltaX: Double, deltaY: Double) = Minecraft12110Input.recordMotion(deltaX, deltaY)
}
