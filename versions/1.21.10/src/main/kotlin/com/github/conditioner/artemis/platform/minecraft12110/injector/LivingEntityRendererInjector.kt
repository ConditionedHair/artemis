package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.world.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/entity/LivingEntityRenderer")
internal object LivingEntityRendererInjector : Injector() {
	private const val MINECRAFT = "net/minecraft/client/Minecraft"

	@Modify("shouldShowName", "(Lnet/minecraft/world/entity/LivingEntity;D)Z")
	fun patchShouldShowName(method: MethodNode) {
		val gui = method.callsTo(hookSymbols, MINECRAFT, "renderNames", "()Z", expected = 1).single()
		val camera = method.callsTo(hookSymbols, MINECRAFT, "getCameraEntity", "()Lnet/minecraft/world/entity/Entity;", expected = 1).single()
		val comparison = generateSequence(camera.next) { it.next }.first { it.opcode >= 0 } as JumpInsnNode
		check(comparison.opcode == IF_ACMPEQ) { "Expected the camera-entity comparison" }
		method.instructions.insert(gui, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagGuiEnabled", "(ZLjava/lang/Object;)Z"))
		})
		method.instructions.insert(camera, callback("nametagIsCamera", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
		comparison.opcode = IFNE
	}

	@JvmStatic
	fun nametagGuiEnabled(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.guiEnabled(vanilla, entity as Entity)

	@JvmStatic
	fun nametagIsCamera(entity: Any, camera: Any?): Boolean = Minecraft12110Nametags.isCameraEntity(entity as Entity, camera as Entity?)
}
