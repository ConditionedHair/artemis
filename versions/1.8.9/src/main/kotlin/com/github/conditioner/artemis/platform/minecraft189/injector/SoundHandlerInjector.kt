package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.LoadingStage
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash

@Hook("net/minecraft/client/audio/SoundHandler")
internal object SoundHandlerInjector : Injector() {
	@JvmStatic
	@Inject("loadSoundResource", "(Lnet/minecraft/util/ResourceLocation;Lnet/minecraft/client/audio/SoundList;)V", At("HEAD"))
	fun onSound() = Minecraft189Splash.advance(LoadingStage.SOUNDS)
}
