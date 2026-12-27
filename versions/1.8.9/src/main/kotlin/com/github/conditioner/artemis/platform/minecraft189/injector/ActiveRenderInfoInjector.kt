package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Camera

@Hook("net/minecraft/client/renderer/ActiveRenderInfo")
internal object ActiveRenderInfoInjector : Injector() {
	@JvmStatic
	@Inject("updateRenderInfo", "(Lnet/minecraft/entity/player/EntityPlayer;Z)V", At("RETURN"))
	fun captureCamera() = Minecraft189Camera.capture()
}
