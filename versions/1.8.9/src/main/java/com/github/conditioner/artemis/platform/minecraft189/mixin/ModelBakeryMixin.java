package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.LoadingStage;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.block.model.ModelBlockDefinition;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelRotation;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ModelBakery.class)
abstract class ModelBakeryMixin {
	@Inject(method = "getModelBlockDefinition", at = @At("HEAD"))
	private void artemis$loadBlockState(ResourceLocation location, CallbackInfoReturnable<ModelBlockDefinition> callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.BLOCK_STATES);
	}

	@Inject(method = "loadModel", at = @At("HEAD"))
	private void artemis$loadModel(ResourceLocation location, CallbackInfoReturnable<ModelBlock> callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.MODELS);
	}

	@Inject(method = "makeItemModel", at = @At("HEAD"))
	private void artemis$makeItemModel(ModelBlock model, CallbackInfoReturnable<ModelBlock> callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.ITEM_MODELS);
	}

	@Inject(
		method = "bakeModel(Lnet/minecraft/client/renderer/block/model/ModelBlock;Lnet/minecraft/client/resources/model/ModelRotation;Z)Lnet/minecraft/client/resources/model/IBakedModel;",
		at = @At("HEAD")
	)
	private void artemis$bakeModel(
		ModelBlock model,
		ModelRotation rotation,
		boolean locked,
		CallbackInfoReturnable<IBakedModel> callback
	) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.BAKING);
	}
}
