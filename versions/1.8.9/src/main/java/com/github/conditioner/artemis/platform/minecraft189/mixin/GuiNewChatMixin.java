package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiNewChat.class)
abstract class GuiNewChatMixin {
	@ModifyConstant(method = "drawChat", constant = @Constant(intValue = 24, ordinal = 0))
	private int artemis$backgroundShift(int vanilla) {
		return vanilla * VanillaOverrides.INSTANCE.getChatBackgroundScalar();
	}

	@Redirect(
		method = "drawChat",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"
		)
	)
	private int artemis$drawText(FontRenderer font, String text, float x, float y, int color) {
		return font.drawString(text, x, y, color, VanillaOverrides.INSTANCE.getChatTextShadow());
	}
}
