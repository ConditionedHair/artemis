package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189CloudCache
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.util.ResourceLocation
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Cached fancy clouds (`docs/OPTIMIZATIONS.md`): `renderCloudsFancy` can return at its head once
 * [Minecraft189CloudCache] has drawn the clouds, and the cache is freed whenever vanilla reloads
 * its renderers or changes world. Kept apart from [RenderGlobalInjector]; both hook the same class.
 */
@Hook("net/minecraft/client/renderer/RenderGlobal")
internal object RenderGlobalCloudInjector : Injector() {
	private const val RENDER_GLOBAL = "net/minecraft/client/renderer/RenderGlobal"
	private const val RENDER_DESC = "(Ljava/lang/Object;Ljava/lang/Object;FII)Z"

	/**
	 * `if (renderCachedClouds(theWorld, locationCloudsPng, partialTicks, pass, cloudTickCounter)) return;`
	 * at HEAD. Locals there are exactly the parameters, so the resume label takes an `F_SAME` frame.
	 */
	@Modify(name = "renderCloudsFancy", desc = "(FI)V")
	fun renderCloudsFancy(method: MethodNode) {
		if (hasCallback(method, "renderCachedClouds")) return
		require(method.access and ACC_STATIC == 0 && method.desc == "(FI)V") {
			"RenderGlobal.renderCloudsFancy is no longer an instance method (FI)V"
		}
		val head = method.instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
		require(head != null && head !is FrameNode) { "RenderGlobal.renderCloudsFancy now starts with a frame or no code" }
		val renderGlobal = hookSymbols[RENDER_GLOBAL]
		val world = hookSymbols.field(RENDER_GLOBAL, "theWorld")
		val texture = hookSymbols.field(RENDER_GLOBAL, "locationCloudsPng")
		val ticks = hookSymbols.field(RENDER_GLOBAL, "cloudTickCounter")
		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, renderGlobal, world, hookSymbols.descriptor("Lnet/minecraft/client/multiplayer/WorldClient;")))
			add(FieldInsnNode(GETSTATIC, renderGlobal, texture, hookSymbols.descriptor("Lnet/minecraft/util/ResourceLocation;")))
			add(VarInsnNode(FLOAD, 1))
			add(VarInsnNode(ILOAD, 2))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, renderGlobal, ticks, "I"))
			add(callback("renderCachedClouds", RENDER_DESC))
			add(JumpInsnNode(IFEQ, vanilla))
			add(InsnNode(RETURN))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	/** loadRenderers HEAD: resource reloads, graphics and VBO changes, render distance changes. */
	@Modify(name = "loadRenderers", desc = "()V")
	fun loadRenderers(method: MethodNode) {
		if (hasCallback(method, "releaseCachedClouds")) return
		method.instructions.insert(callback("releaseCachedClouds", "()V"))
	}

	/** setWorldAndLoadRenderers HEAD: every world change, and the null world on leaving one. */
	@Modify(name = "setWorldAndLoadRenderers", desc = "(Lnet/minecraft/client/multiplayer/WorldClient;)V")
	fun setWorldAndLoadRenderers(method: MethodNode) {
		if (hasCallback(method, "releaseCachedClouds")) return
		method.instructions.insert(callback("releaseCachedClouds", "()V"))
	}

	/** renderCloudsFancy HEAD; true skips vanilla's immediate rebuild for this pass. */
	@JvmStatic
	fun renderCachedClouds(world: Any?, texture: Any?, partialTicks: Float, pass: Int, cloudTicks: Int): Boolean =
		Minecraft189CloudCache.render(world as WorldClient?, texture as ResourceLocation?, partialTicks, pass, cloudTicks)

	@JvmStatic
	fun releaseCachedClouds() = Minecraft189CloudCache.release()
}
