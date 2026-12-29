package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelRenderer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/model/ModelHumanoidHead")
internal object ModelHumanoidHeadInjector : Injector() {
	@Modify("<init>", "()V")
	fun patchConstructor(method: MethodNode) {
		if (hasCallback(method, "raisedHead")) return
		val store = method.instructions.toArray().single { it.opcode == PUTFIELD } as FieldInsnNode
		method.instructions.insertBefore(store, InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("raisedHead", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
			add(TypeInsnNode(CHECKCAST, Type.getType(store.desc).internalName))
		})
	}

	@JvmStatic
	fun raisedHead(vanilla: Any, model: Any): Any =
		Minecraft189SkinLayers.installHead(vanilla as ModelRenderer, model as ModelBase)
}
