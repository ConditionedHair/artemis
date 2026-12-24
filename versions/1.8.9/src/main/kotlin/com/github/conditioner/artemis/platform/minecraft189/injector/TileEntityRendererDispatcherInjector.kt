package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mod.impl.optimizations.culling.EntityCulling

@Hook("net/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher")
internal object TileEntityRendererDispatcherInjector : Injector() {
	@JvmStatic
	@Inject("renderTileEntity", "(Lnet/minecraft/tileentity/TileEntity;FI)V", At("HEAD"), Effect.SKIP)
	fun cullingBlockEntityCulled(dispatcher: Any, blockEntity: Any): Boolean =
		EntityCulling.blockEntityHidden(blockEntity)
}
