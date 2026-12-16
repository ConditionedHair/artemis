package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.world.entity.Entity
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Every renderer's name decision is stored here, including those that bypass LivingEntityRenderer. */
@Hook("net/minecraft/client/renderer/entity/EntityRenderer")
internal object EntityRendererInjector : Injector() {
	@Modify("extractRenderState", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V")
	fun patchExtractRenderState(method: MethodNode) {
		val show = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.owner == "hnx" && it.name == "a" && it.desc == "(Lcdv;D)Z" }
		method.instructions.insert(show, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagVisible", "(ZLjava/lang/Object;)Z"))
		})
	}

	/** After shouldShowName. */
	@JvmStatic
	fun nametagVisible(vanilla: Boolean, entity: Any): Boolean = Minecraft12110Nametags.nameVisible(vanilla, entity as Entity)
}
