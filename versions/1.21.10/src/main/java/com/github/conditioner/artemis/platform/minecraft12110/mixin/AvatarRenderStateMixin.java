package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeShape;
import com.github.conditioner.artemis.platform.minecraft12110.CapeShapeHolder;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class AvatarRenderStateMixin implements CapeShapeHolder {
	@Unique
	private CapeShape artemis$capeShape;

	@Override
	public CapeShape artemis$capeShape() {
		return artemis$capeShape;
	}

	@Override
	public void artemis$holdCapeShape(CapeShape shape) {
		artemis$capeShape = shape;
	}
}
