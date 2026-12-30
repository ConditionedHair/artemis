package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.gui.GuiIngame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiIngame.class)
abstract class GuiIngameMixin {
	@Shadow
	private int lastPlayerHealth;

	@Redirect(
		method = "renderPlayerStats",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/GuiIngame;lastPlayerHealth:I", opcode = 180)
	)
	private int artemis$flashingHealth(GuiIngame gui) {
		return VanillaOverrides.INSTANCE.flashingHealth(lastPlayerHealth);
	}
}
