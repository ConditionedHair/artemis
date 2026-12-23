package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/PauseScreen")
internal object PauseScreenInjector : Injector() {
	private const val PAUSE_SCREEN = "net/minecraft/client/gui/screens/PauseScreen"

	@Modify("createPauseMenu", "()V")
	fun patchCreatePauseMenu(method: MethodNode) {
		if (hasCallback(method, "addModulesButton")) return
		val name = hookSymbols.field(PAUSE_SCREEN, "disconnectButton")
		val store =
			method.instructions.toArray().filterIsInstance<FieldInsnNode>().single { it.opcode == PUTFIELD && it.name == name }
		val end = method.instructions.toArray().filter { it.opcode == RETURN }
		check(end.size == 1) { "PauseScreen.createPauseMenu returns ${end.size} times, expected once" }
		method.instructions.insertBefore(end.single(), InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, store.owner, store.name, store.desc))
			add(callback("addModulesButton", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}

	@JvmStatic
	fun addModulesButton(screen: Any, disconnectButton: Any?) =
		Minecraft12110Controls.addModulesButton(screen, disconnectButton)
}
