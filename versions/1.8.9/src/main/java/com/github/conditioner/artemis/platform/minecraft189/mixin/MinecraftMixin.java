package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.client.ArtemisClient;
import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.CloseGameEvent;
import com.github.conditioner.artemis.event.impl.TickEvent;
import com.github.conditioner.artemis.platform.minecraft189.LoadingStage;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChest;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189LegacyAnimations;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.settings.GameSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	public GameSettings gameSettings;

	@Inject(method = "run", at = @At("HEAD"))
	private void artemis$start(CallbackInfo callback) {
		ArtemisClient.INSTANCE.initialize("1.8.9");
		System.out.println("[Artemis] Started on Minecraft 1.8.9");
	}

	@Inject(method = "drawSplashScreen", at = @At("HEAD"), cancellable = true)
	private void artemis$beginSplash(TextureManager textures, CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.begin();
		callback.cancel();
	}

	@Inject(
		method = "startGame",
		at = {
			@At(value = "NEW", target = "Lnet/minecraft/client/renderer/entity/RenderItem;"),
			@At(value = "NEW", target = "Lnet/minecraft/client/renderer/RenderGlobal;")
		},
		require = 2
	)
	private void artemis$createRenderers(CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.RENDERERS);
	}

	@Inject(method = "startGame", at = @At("RETURN"))
	private void artemis$completeSplash(CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.complete();
	}

	@Inject(
		method = "runGameLoop",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;updateDisplay()V")
	)
	private void artemis$drawSplashEnding(CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.drawEnding();
	}

	@Inject(
		method = "runGameLoop",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;checkGLError(Ljava/lang/String;)V", ordinal = 0)
	)
	private void artemis$handleScreenInput(CallbackInfo callback) {
		Minecraft189Input.INSTANCE.handleScreenInput();
	}

	@Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z", remap = false))
	private boolean artemis$nextMouseEvent() {
		return Minecraft189Input.INSTANCE.nextMouseEvent();
	}

	@Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Keyboard;next()Z", remap = false))
	private boolean artemis$nextKeyboardEvent() {
		return Minecraft189Input.INSTANCE.nextKeyboardEvent();
	}

	@Inject(method = "runTick", at = @At("RETURN"))
	private void artemis$tick(CallbackInfo callback) {
		Minecraft189LegacyAnimations.INSTANCE.tick();
		EventManager.INSTANCE.call(new TickEvent());
	}

	@Inject(method = "dispatchKeypresses", at = @At("HEAD"))
	private void artemis$dispatchKey(CallbackInfo callback) {
		Minecraft189Input.INSTANCE.dispatchKeyEvent();
	}

	@ModifyConstant(method = "clickMouse", constant = @Constant(intValue = 10), require = 2)
	private int artemis$removeHitDelay(int vanilla) {
		return 0;
	}

	@Inject(method = "rightClickMouse", at = @At("HEAD"))
	private void artemis$useItem(CallbackInfo callback) {
		Minecraft189EnderChest.INSTANCE.onUse();
	}

	@Redirect(
		method = "rightClickMouse",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/PlayerControllerMP;getIsHittingBlock()Z")
	)
	private boolean artemis$blocksItemUse(PlayerControllerMP controller) {
		return Minecraft189LegacyAnimations.INSTANCE.blocksItemUse(controller);
	}

	@ModifyConstant(method = "getLimitFramerate", constant = @Constant(intValue = 30))
	private int artemis$menuFrameRate(int vanilla) {
		return Math.min(gameSettings.limitFramerate, 60);
	}

	@Redirect(
		method = {"loadWorld(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V", "launchIntegratedServer"},
		at = @At(value = "INVOKE", target = "Ljava/lang/System;gc()V", remap = false),
		require = 2
	)
	private void artemis$skipCollection() {
	}

	@Inject(method = "shutdownMinecraftApplet", at = @At("HEAD"))
	private void artemis$close(CallbackInfo callback) {
		EventManager.INSTANCE.call(new CloseGameEvent());
	}
}
