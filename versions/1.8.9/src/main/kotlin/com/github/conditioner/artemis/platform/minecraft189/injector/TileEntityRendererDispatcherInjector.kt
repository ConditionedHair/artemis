package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.tileentity.TileEntity

@Hook("net/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher")
internal object TileEntityRendererDispatcherInjector : Injector() {
	@JvmStatic
	@Inject("renderTileEntity", "(Lnet/minecraft/tileentity/TileEntity;FI)V", At("HEAD"), Effect.SKIP)
	fun cullingBlockEntityCulled(dispatcher: Any, blockEntity: Any): Boolean =
		Minecraft189EntityCulling.blockEntityCulled(blockEntity as TileEntity)
}
