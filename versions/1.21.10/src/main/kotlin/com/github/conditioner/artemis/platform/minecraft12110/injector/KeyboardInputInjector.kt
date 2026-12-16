package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Vanilla builds this tick's Input record here; the sneak and sprint key states pass through Artemis first. */
@Hook("net/minecraft/client/player/KeyboardInput")
internal object KeyboardInputInjector : Injector() {
	@Modify("tick", "()V")
	fun patchTick(method: MethodNode) {
		val reads = method.instructions.toArray().filterIsInstance<FieldInsnNode>().filter { it.owner == "gad" && it.opcode == GETFIELD }
		for ((field, name) in listOf("y" to "sneakKey", "z" to "sprintKey")) {
			val read = reads.single { it.name == field && it.desc == "Lfzx;" }
			val isDown = generateSequence(read.next) { it.next }.first { it.opcode >= 0 } as? MethodInsnNode
			check(isDown?.owner == "fzx" && isDown.name == "f" && isDown.desc == "()Z") { "Expected KeyMapping.isDown after Options.$field" }
			method.instructions.insert(isDown, callback(name, "(Z)Z"))
		}
	}

	/** After keyShift.isDown(). */
	@JvmStatic
	fun sneakKey(down: Boolean): Boolean = Minecraft12110Input.sneakKey(down)

	/** After keySprint.isDown(). */
	@JvmStatic
	fun sprintKey(down: Boolean): Boolean = Minecraft12110Input.sprintKey(down)
}
