package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.LoadingStage;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundList;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundHandler.class)
abstract class SoundHandlerMixin {
	@Inject(method = "loadSoundResource", at = @At("HEAD"))
	private void artemis$loadSound(ResourceLocation location, SoundList sounds, CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.SOUNDS);
	}
}
