package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.PlayerJumpEvent;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
abstract class EntityLivingBaseMixin extends Entity {
	private EntityLivingBaseMixin(World world) {
		super(world);
	}

	@Inject(method = "getLook", at = @At("HEAD"), cancellable = true)
	private void artemis$lookWithoutDelay(float partialTicks, CallbackInfoReturnable<Vec3> callback) {
		if ((Object) this instanceof EntityPlayerSP) callback.setReturnValue(super.getLook(partialTicks));
	}

	@Inject(method = "jump", at = @At("RETURN"))
	private void artemis$jumped(CallbackInfo callback) {
		EventManager.INSTANCE.call(new PlayerJumpEvent(this));
	}
}
