package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Splash;
import com.github.conditioner.artemis.ui.splash.SplashAnimation;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
	@Shadow
	@Final
	private ReloadInstance reload;

	@Inject(
		method = "render",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/ReloadInstance;getActualProgress()F")
	)
	private void artemis$reportProgress(
		GuiGraphics graphics,
		int mouseX,
		int mouseY,
		float partialTick,
		CallbackInfo callback
	) {
		Minecraft12110Splash.INSTANCE.report(reload.getActualProgress());
	}

	@ModifyVariable(method = "render", at = @At("STORE"), index = 9)
	private float artemis$fadeOut(float vanilla) {
		return Minecraft12110Splash.INSTANCE.fadeOut(vanilla);
	}

	@ModifyArg(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;replaceAlpha(II)I",
			ordinal = 0
		),
		index = 1
	)
	private int artemis$revealScreen(int alpha) {
		return Minecraft12110Splash.INSTANCE.backgroundAlpha(alpha);
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;white(F)I"))
	private float artemis$hideLogo(float opacity) {
		return 0F;
	}

	@Redirect(
		method = "render",
		at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I", remap = false),
		require = 3
	)
	private int artemis$background(IntSupplier vanilla) {
		return SplashAnimation.Companion.getBackground().getRGB();
	}

	@Inject(method = "drawProgressBar", at = @At("HEAD"), cancellable = true)
	private void artemis$hideProgressBar(
		GuiGraphics graphics,
		int left,
		int top,
		int right,
		int bottom,
		float opacity,
		CallbackInfo callback
	) {
		callback.cancel();
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/Util;getMillis()J"))
	private void artemis$completeSplash(CallbackInfo callback) {
		Minecraft12110Splash.INSTANCE.complete();
	}
}
