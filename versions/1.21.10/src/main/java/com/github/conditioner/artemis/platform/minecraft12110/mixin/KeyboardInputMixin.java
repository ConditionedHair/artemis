package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(KeyboardInput.class)
abstract class KeyboardInputMixin {
	@ModifyArg(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Input;<init>(ZZZZZZZ)V"),
		index = 5
	)
	private boolean artemis$sneak(boolean down) {
		return Minecraft12110Input.INSTANCE.sneakKey(down);
	}

	@ModifyArg(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Input;<init>(ZZZZZZZ)V"),
		index = 6
	)
	private boolean artemis$sprint(boolean down) {
		return Minecraft12110Input.INSTANCE.sprintKey(down);
	}
}
