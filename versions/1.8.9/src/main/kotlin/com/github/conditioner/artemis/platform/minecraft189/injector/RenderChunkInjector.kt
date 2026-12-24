package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RegionRenderer
import net.minecraft.client.renderer.chunk.RenderChunk

@Hook("net/minecraft/client/renderer/chunk/RenderChunk")
internal object RenderChunkInjector : Injector() {
	@JvmStatic
	@Inject("deleteGlResources", "()V", At("HEAD"))
	fun deleteRegionSection(chunk: Any) = Minecraft189RegionRenderer.deleteSection(chunk as RenderChunk)
}
