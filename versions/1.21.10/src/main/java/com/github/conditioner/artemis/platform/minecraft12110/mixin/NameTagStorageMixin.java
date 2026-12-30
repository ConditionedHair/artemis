package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NameTagFeatureRenderer.Storage.class)
abstract class NameTagStorageMixin {
	@ModifyVariable(method = "add", at = @At("HEAD"), argsOnly = true)
	private Vec3 artemis$submitNametag(
		Vec3 attachment,
		PoseStack pose,
		Vec3 vanillaAttachment,
		int yOffset,
		Component text,
		boolean seeThrough,
		int light,
		double distance,
		CameraRenderState camera
	) {
		NameTagFeatureRenderer.Storage storage = (NameTagFeatureRenderer.Storage) (Object) this;
		return Minecraft12110Nametags.INSTANCE.submit(
			storage,
			pose,
			attachment,
			yOffset,
			text,
			seeThrough,
			light,
			distance,
			camera
		);
	}

	@Inject(method = "clear", at = @At("HEAD"))
	private void artemis$clearNametags(CallbackInfo callback) {
		Minecraft12110Nametags.INSTANCE.clear((NameTagFeatureRenderer.Storage) (Object) this);
	}
}
