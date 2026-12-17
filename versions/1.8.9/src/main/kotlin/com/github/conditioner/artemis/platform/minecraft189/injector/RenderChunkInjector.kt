package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RegionRenderer
import net.minecraft.client.renderer.chunk.RenderChunk
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Region terrain renderer: a section whose GL resources vanilla deletes (only when
 * `ViewFrustum.deleteGlResources` discards the whole frustum) frees its region allocations too.
 * `ListedRenderChunk` overrides `deleteGlResources` and calls this one first.
 */
@Hook("net/minecraft/client/renderer/chunk/RenderChunk")
internal object RenderChunkInjector : Injector() {
	@Modify(name = "deleteGlResources", desc = "()V")
	fun deleteGlResources(method: MethodNode) {
		if (hasCallback(method, "deleteRegionSection")) return
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("deleteRegionSection", "(Ljava/lang/Object;)V"))
		})
	}

	/** deleteGlResources HEAD. */
	@JvmStatic
	fun deleteRegionSection(chunk: Any) = Minecraft189RegionRenderer.deleteSection(chunk as RenderChunk)
}
