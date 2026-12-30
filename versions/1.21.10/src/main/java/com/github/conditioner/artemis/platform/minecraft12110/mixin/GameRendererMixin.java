package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.client.ArtemisClient;
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Camera;
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Shadow
	@Final
	private GuiRenderState guiRenderState;

	@ModifyVariable(
		method = "render",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V")
	)
	private GuiGraphics artemis$renderFrame(GuiGraphics graphics) {
		((Minecraft12110Platform) ArtemisClient.INSTANCE.getPlatform()).renderFrame(graphics, guiRenderState);
		return graphics;
	}

	@ModifyArg(
		method = "renderLevel",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/PerspectiveProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
		)
	)
	private Matrix4f artemis$captureCamera(Matrix4f projection) {
		Minecraft12110Camera.INSTANCE.capture(projection);
		return projection;
	}
}
