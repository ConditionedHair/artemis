package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.SubmitNodeCollection
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer")
internal object NameTagFeatureRendererInjector : Injector() {
	@Modify(
		"render",
		"(Lnet/minecraft/client/renderer/SubmitNodeCollection;Lnet/minecraft/client/renderer/MultiBufferSource\$BufferSource;Lnet/minecraft/client/gui/Font;)V",
	)
	fun patchRender(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ALOAD, 3))
			add(callback("nametagsRender", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}

	@JvmStatic
	fun nametagsRender(collection: Any, buffers: Any, font: Any) =
		Minecraft12110Nametags.render((collection as SubmitNodeCollection).nameTagSubmits, buffers as MultiBufferSource, font as Font)
}
