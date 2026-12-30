package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Freelook;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private Entity entity;

	@ModifyArg(
		method = "setup",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"),
		slice = @Slice(to = @At(value = "CONSTANT", args = "floatValue=180.0F")),
		index = 0,
		require = 2
	)
	private float artemis$yaw(float vanilla) {
		return Minecraft12110Freelook.INSTANCE.yaw(entity, vanilla);
	}

	@ModifyArg(
		method = "setup",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"),
		slice = @Slice(to = @At(value = "CONSTANT", args = "floatValue=180.0F")),
		index = 1,
		require = 2
	)
	private float artemis$pitch(float vanilla) {
		return Minecraft12110Freelook.INSTANCE.pitch(entity, vanilla);
	}

	@ModifyArg(
		method = "setup",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F")
	)
	private float artemis$cameraDistance(float vanilla) {
		return vanilla * (float) VanillaOverrides.INSTANCE.getCameraDistanceScale();
	}
}
