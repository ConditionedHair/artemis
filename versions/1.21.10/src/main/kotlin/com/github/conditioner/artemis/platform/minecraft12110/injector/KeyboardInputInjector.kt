package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/player/KeyboardInput")
internal object KeyboardInputInjector : Injector() {
	private const val OPTIONS = "net/minecraft/client/Options"
	private const val KEY_MAPPING = "net/minecraft/client/KeyMapping"

	@Modify("tick", "()V")
	fun patchTick(method: MethodNode) {
		val keyMapping = hookSymbols[KEY_MAPPING]
		val reads = method.instructions.toArray().filterIsInstance<FieldInsnNode>().filter { it.owner == hookSymbols[OPTIONS] && it.opcode == GETFIELD }
		for ((field, name) in listOf("keyShift" to "sneakKey", "keySprint" to "sprintKey")) {
			val read = reads.single { it.name == hookSymbols.field(OPTIONS, field) && it.desc == "L$keyMapping;" }
			val isDown = generateSequence(read.next) { it.next }.first { it.opcode >= 0 } as? MethodInsnNode
			check(isDown?.owner == keyMapping && isDown.name == hookSymbols.method(KEY_MAPPING, "isDown", "()Z") && isDown.desc == "()Z") { "Expected KeyMapping.isDown after Options.$field" }
			method.instructions.insert(isDown, callback(name, "(Z)Z"))
		}
	}

	@JvmStatic
	fun sneakKey(down: Boolean): Boolean = Minecraft12110Input.sneakKey(down)

	@JvmStatic
	fun sprintKey(down: Boolean): Boolean = Minecraft12110Input.sprintKey(down)
}
