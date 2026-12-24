package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.hud.Minecraft189LayerCache
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/GlStateManager")
internal object GlStateManagerInjector : Injector() {
	@Modify("tryBlendFuncSeparate", "(IIII)V")
	fun patchTryBlendFuncSeparate(method: MethodNode) {
		if (hasCallback(method, "captureSrcAlpha")) return
		require(method.access and ACC_STATIC != 0 && method.desc == "(IIII)V") {
			"GlStateManager.tryBlendFuncSeparate is no longer static (IIII)V"
		}
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ILOAD, 2))
			add(callback("captureSrcAlpha", "(I)I"))
			add(VarInsnNode(ISTORE, 2))
			add(VarInsnNode(ILOAD, 3))
			add(callback("captureDstAlpha", "(I)I"))
			add(VarInsnNode(ISTORE, 3))
		})
	}

	@JvmStatic
	fun captureSrcAlpha(factor: Int): Int = if (Minecraft189LayerCache.capturing) GL11.GL_ONE else factor

	@JvmStatic
	fun captureDstAlpha(factor: Int): Int = if (Minecraft189LayerCache.capturing) GL11.GL_ONE_MINUS_SRC_ALPHA else factor

	@JvmStatic
	@Inject("blendFunc", "(II)V", At("HEAD"), Effect.SKIP)
	fun redirectBlendFunc(source: Int, destination: Int): Boolean {
		if (!Minecraft189LayerCache.capturing) return false
		GlStateManager.tryBlendFuncSeparate(source, destination, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
		return true
	}
}
