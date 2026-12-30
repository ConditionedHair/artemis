package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110ShulkerPreview;
import com.github.conditioner.artemis.platform.minecraft12110.ShulkerPreviewTooltip;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void artemis$previewContents(CallbackInfoReturnable<Optional<TooltipComponent>> callback) {
		if (callback.getReturnValue().isPresent()) return;
		ShulkerPreviewTooltip preview = Minecraft12110ShulkerPreview.INSTANCE.preview((ItemStack) (Object) this);
		if (preview != null) callback.setReturnValue(Optional.of(preview));
	}

	@Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
	private <T extends TooltipProvider> void artemis$describeContents(
		DataComponentType<T> type,
		Item.TooltipContext context,
		TooltipDisplay display,
		Consumer<Component> lines,
		TooltipFlag flag,
		CallbackInfo callback
	) {
		if (type != DataComponents.CONTAINER) return;
		if (Minecraft12110ShulkerPreview.INSTANCE.describe((ItemStack) (Object) this, lines)) callback.cancel();
	}
}
