package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void artemis$hideEffectIcons(GuiGraphics graphics, DeltaTracker ticks, CallbackInfo callback) {
		if (VanillaOverrides.INSTANCE.getHidesEffectIcons()) callback.cancel();
	}
}
