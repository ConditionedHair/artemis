package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import net.minecraft.client.Camera

@Hook("net/minecraft/client/renderer/LevelRenderer")
internal object LevelRendererInjector : Injector() {
	@JvmStatic
	@Inject("extractVisibleEntities", "(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/LevelRenderState;)V", At("HEAD"))
	fun cullingBeginFrame(renderer: Any, camera: Any) = Minecraft12110EntityCulling.beginFrame(camera as Camera)

	@JvmStatic
	@Inject("extractVisibleBlockEntities", "(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/LevelRenderState;)V", At("RETURN"))
	fun cullingEndFrame() = Minecraft12110EntityCulling.endFrame()
}
