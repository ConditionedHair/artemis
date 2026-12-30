package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.model.ModelBiped;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ModelBiped.class)
abstract class ModelBipedMixin {
	@ModifyConstant(method = "setRotationAngles", constant = @Constant(floatValue = (float) (-Math.PI / 6)))
	private float artemis$blockingArmYaw(float vanilla) {
		return VanillaOverrides.INSTANCE.blockingArmYaw(vanilla);
	}
}
