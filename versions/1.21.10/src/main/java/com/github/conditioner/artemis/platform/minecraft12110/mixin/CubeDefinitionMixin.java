package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.CapeCube;
import com.github.conditioner.artemis.platform.minecraft12110.SkinLayerCube;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CubeDefinition.class)
abstract class CubeDefinitionMixin {
	@Inject(method = "bake", at = @At("RETURN"), cancellable = true)
	private void artemis$replaceCube(int width, int height, CallbackInfoReturnable<ModelPart.Cube> callback) {
		callback.setReturnValue(CapeCube.Companion.replacing(SkinLayerCube.Companion.replacing(callback.getReturnValue())));
	}
}
