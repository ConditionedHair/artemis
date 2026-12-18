package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.hud.Minecraft189LayerCache
import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/GlStateManager")
internal object GlStateManagerInjector : Injector() {
	@Modify(name = "tryBlendFuncSeparate", desc = "(IIII)V")
	fun tryBlendFuncSeparate(method: MethodNode) {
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

	@Modify(name = "blendFunc", desc = "(II)V")
	fun blendFunc(method: MethodNode) {
		if (hasCallback(method, "redirectBlendFunc")) return
		require(method.access and ACC_STATIC != 0 && method.desc == "(II)V") {
			"GlStateManager.blendFunc is no longer static (II)V"
		}
		val head = method.instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
		require(head != null && head !is FrameNode) { "GlStateManager.blendFunc now starts with a frame or no code" }
		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ILOAD, 0))
			add(VarInsnNode(ILOAD, 1))
			add(callback("redirectBlendFunc", "(II)Z"))
			add(JumpInsnNode(IFEQ, vanilla))
			add(InsnNode(RETURN))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	@JvmStatic
	fun captureSrcAlpha(factor: Int): Int = if (Minecraft189LayerCache.capturing) GL11.GL_ONE else factor

	@JvmStatic
	fun captureDstAlpha(factor: Int): Int = if (Minecraft189LayerCache.capturing) GL11.GL_ONE_MINUS_SRC_ALPHA else factor

	@JvmStatic
	fun redirectBlendFunc(source: Int, destination: Int): Boolean {
		if (!Minecraft189LayerCache.capturing) return false
		GlStateManager.tryBlendFuncSeparate(source, destination, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
		return true
	}
}
