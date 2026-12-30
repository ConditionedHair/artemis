package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input;
import net.minecraft.util.MouseHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHelper.class)
abstract class MouseHelperMixin {
	@Shadow
	public int deltaX;

	@Shadow
	public int deltaY;

	@Inject(method = "mouseXYChange", at = @At("RETURN"))
	private void artemis$recordMotion(CallbackInfo callback) {
		Minecraft189Input.INSTANCE.recordMotion(deltaX, -deltaY);
	}
}
