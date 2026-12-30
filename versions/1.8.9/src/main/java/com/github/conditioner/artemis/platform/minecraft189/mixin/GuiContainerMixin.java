package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.ContainerCloseEvent;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiContainer.class)
abstract class GuiContainerMixin {
	@Inject(method = "onGuiClosed", at = @At("HEAD"))
	private void artemis$closed(CallbackInfo callback) {
		EventManager.INSTANCE.call(new ContainerCloseEvent(this));
	}
}
