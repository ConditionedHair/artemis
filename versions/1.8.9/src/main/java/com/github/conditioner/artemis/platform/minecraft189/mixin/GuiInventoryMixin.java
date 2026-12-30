package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GuiInventory.class)
abstract class GuiInventoryMixin {
	@Redirect(
		method = "drawEntityOnScreen",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/RenderManager;renderEntityWithPosYaw(Lnet/minecraft/entity/Entity;DDDFF)Z")
	)
	private static boolean artemis$renderEntity(
		RenderManager manager,
		Entity entity,
		double x,
		double y,
		double z,
		float yaw,
		float partialTicks
	) {
		return Minecraft189Nametags.INSTANCE.renderInventoryEntity(manager, entity, x, y, z, yaw, partialTicks);
	}
}
