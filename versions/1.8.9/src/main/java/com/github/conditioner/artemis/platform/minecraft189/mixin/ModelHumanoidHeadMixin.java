package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelHumanoidHead;
import net.minecraft.client.model.ModelRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelHumanoidHead.class)
abstract class ModelHumanoidHeadMixin {
	@Shadow
	@Final
	@Mutable
	private ModelRenderer head;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void artemis$installLayer(CallbackInfo callback) {
		head = Minecraft189SkinLayers.INSTANCE.installHead(head, (ModelBase) (Object) this);
	}
}
