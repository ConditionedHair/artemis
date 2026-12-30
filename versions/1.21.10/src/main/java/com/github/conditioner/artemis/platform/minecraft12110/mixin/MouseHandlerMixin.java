package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@Shadow
	private double accumulatedDX;

	@Shadow
	private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"))
	private void artemis$recordMotion(double movementTime, CallbackInfo callback) {
		Minecraft12110Input.INSTANCE.recordMotion(accumulatedDX, accumulatedDY);
	}

	@Inject(method = "onButton", at = @At("HEAD"))
	private void artemis$dispatchButton(long window, MouseButtonInfo info, int action, CallbackInfo callback) {
		Minecraft12110Input.INSTANCE.dispatchButtonEvent(window, info.button(), action);
	}
}
