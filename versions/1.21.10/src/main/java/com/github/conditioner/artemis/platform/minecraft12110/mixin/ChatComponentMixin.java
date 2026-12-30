package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
	@Redirect(
		method = "lambda$render$1",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V")
	)
	private void artemis$drawLine(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color) {
		graphics.drawString(font, text, x, y, color, VanillaOverrides.INSTANCE.getChatTextShadow());
	}

	@Redirect(
		method = "render",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V")
	)
	private void artemis$drawQueueNotice(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
		graphics.drawString(font, text, x, y, color, VanillaOverrides.INSTANCE.getChatTextShadow());
	}
}
