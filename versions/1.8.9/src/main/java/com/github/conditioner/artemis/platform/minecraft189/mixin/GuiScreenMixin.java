package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiScreen.class)
abstract class GuiScreenMixin {
	@Redirect(method = "handleInput", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;next()Z", remap = false))
	private boolean artemis$nextMouseEvent() {
		return Minecraft189Input.INSTANCE.nextMouseEvent();
	}

	@Redirect(method = "handleInput", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Keyboard;next()Z", remap = false))
	private boolean artemis$nextKeyboardEvent() {
		return Minecraft189Input.INSTANCE.nextKeyboardEvent();
	}
}
