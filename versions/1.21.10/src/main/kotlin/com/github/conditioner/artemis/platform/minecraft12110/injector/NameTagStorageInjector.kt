package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer
import net.minecraft.client.renderer.state.CameraRenderState
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.Vec3

@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer\$Storage")
internal object NameTagStorageInjector : Injector() {
	@JvmStatic
	@Inject("add", "(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZIDLnet/minecraft/client/renderer/state/CameraRenderState;)V", At("HEAD"), Effect.REPLACE_ARGUMENT, argument = 2)
	fun nametagSubmit(
		storage: Any,
		poseStack: Any,
		attachment: Any?,
		yOffset: Int,
		text: Any,
		seeThrough: Boolean,
		light: Int,
		distance: Double,
		camera: Any,
	): Any? = Minecraft12110Nametags.submit(
		storage as NameTagFeatureRenderer.Storage, poseStack as PoseStack, attachment as Vec3?, yOffset,
		text as Component, seeThrough, light, distance, camera as CameraRenderState,
	)

	@JvmStatic
	@Inject("clear", "()V", At("HEAD"))
	fun nametagsCleared(storage: Any) = Minecraft12110Nametags.clear(storage as NameTagFeatureRenderer.Storage)
}
