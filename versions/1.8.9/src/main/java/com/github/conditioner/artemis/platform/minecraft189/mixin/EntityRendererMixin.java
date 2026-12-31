package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.RenderGuiEvent;
import com.github.conditioner.artemis.mod.VanillaOverrides;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Freelook;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189OldAnimations;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189VolumetricClouds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Shadow
	private Minecraft mc;

	@Shadow
	private float fovModifierHand;

	@Shadow
	private float fovModifierHandPrev;

	@Inject(method = "updateCameraAndRender", at = @At("RETURN"))
	private void artemis$renderGui(float partialTicks, long frameStart, CallbackInfo callback) {
		EventManager.INSTANCE.call(new RenderGuiEvent());
	}

	@ModifyVariable(method = "getFOVModifier", at = @At(value = "STORE", ordinal = 2), index = 4)
	private float artemis$fieldOfView(float vanilla, float partialTicks, boolean usesSetting) {
		boolean sprinting = mc.thePlayer != null && mc.thePlayer.isSprinting();
		return VanillaOverrides.INSTANCE.fieldOfView(
			mc.gameSettings.fovSetting,
			fovModifierHandPrev,
			fovModifierHand,
			partialTicks,
			sprinting
		);
	}

	@Inject(method = {"orientCamera", "updateFogColor"}, at = @At("HEAD"), require = 2)
	private void artemis$beginView(float partialTicks, CallbackInfo callback) {
		Minecraft189Freelook.INSTANCE.beginView();
	}

	@Inject(method = {"orientCamera", "updateFogColor"}, at = @At("RETURN"), require = 2)
	private void artemis$endView(float partialTicks, CallbackInfo callback) {
		Minecraft189Freelook.INSTANCE.endView();
	}

	@ModifyVariable(method = "orientCamera", at = @At(value = "STORE", ordinal = 0), index = 10)
	private double artemis$cameraDistance(double vanilla) {
		return vanilla * VanillaOverrides.INSTANCE.getCameraDistanceScale();
	}

	@Redirect(
		method = {"orientCamera", "renderWorldDirections"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEyeHeight()F"),
		require = 2
	)
	private float artemis$eyeHeight(Entity viewer, float partialTicks) {
		return Minecraft189OldAnimations.INSTANCE.eyeHeight(viewer, partialTicks);
	}

	@ModifyArg(
		method = "hurtCameraEffect",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/MathHelper;sin(F)F")
	)
	private float artemis$hurtShakeAngle(float vanilla) {
		return VanillaOverrides.INSTANCE.hurtShakeAngle(vanilla);
	}

	@Inject(method = "renderCloudsCheck", at = @At("HEAD"), cancellable = true)
	private void artemis$replaceClouds(RenderGlobal renderer, float partialTicks, int pass, CallbackInfo callback) {
		if (Minecraft189VolumetricClouds.INSTANCE.replacesVanilla(partialTicks)) callback.cancel();
	}

	@Inject(
		method = "renderWorldPass",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/particle/EffectRenderer;renderLitParticles(Lnet/minecraft/entity/Entity;F)V"
		),
		allow = 1
	)
	private void artemis$renderCloudsAbove(int pass, float partialTicks, long finishTime, CallbackInfo callback) {
		Minecraft189VolumetricClouds.INSTANCE.renderBeforeParticles(partialTicks);
	}

	@Inject(
		method = "renderWorldPass",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/EntityRenderer;renderHand:Z"),
		allow = 1
	)
	private void artemis$renderCloudsBelow(int pass, float partialTicks, long finishTime, CallbackInfo callback) {
		Minecraft189VolumetricClouds.INSTANCE.renderAfterWater(partialTicks);
	}
}
