package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.world.entity.Entity
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Direct port of 1.8.9's canRenderName patch: only the F1 operand and the camera comparison change. */
@Hook("net/minecraft/client/renderer/entity/LivingEntityRenderer")
internal object LivingEntityRendererInjector : Injector() {
	@Modify("shouldShowName", "(Lnet/minecraft/world/entity/LivingEntity;D)Z")
	fun patchShouldShowName(method: MethodNode) {
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val gui = calls.single { it.owner == "fzz" && it.name == "S" && it.desc == "()Z" }
		val camera = calls.single { it.owner == "fzz" && it.name == "au" && it.desc == "()Lcdv;" }
		val comparison = generateSequence(camera.next) { it.next }.first { it.opcode >= 0 } as JumpInsnNode
		check(comparison.opcode == IF_ACMPEQ) { "Expected the camera-entity comparison" }
		method.instructions.insert(gui, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagGuiEnabled", "(ZLjava/lang/Object;)Z"))
		})
		// Stack is [entity, camera]; the callback's true takes vanilla's "same entity" exit.
		method.instructions.insert(camera, callback("nametagIsCamera", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
		comparison.opcode = IFNE
	}

	/** After Minecraft.renderNames(). */
	@JvmStatic
	fun nametagGuiEnabled(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.guiEnabled(vanilla, entity as Entity)

	/** In place of `entity == getCameraEntity()`. */
	@JvmStatic
	fun nametagIsCamera(entity: Any, camera: Any?): Boolean = Minecraft12110Nametags.isCameraEntity(entity as Entity, camera as Entity?)
}
