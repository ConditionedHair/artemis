package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ItemGlint
import net.minecraft.client.resources.model.IBakedModel

@Hook("net/minecraft/client/renderer/entity/RenderItem")
internal object RenderItemInjector : Injector() {
	@JvmStatic
	@Inject("renderItemIntoGUI", "(Lnet/minecraft/item/ItemStack;II)V", At("HEAD"))
	fun enterSlot() = Minecraft189ItemGlint.enterSlot()

	@JvmStatic
	@Inject("renderItemIntoGUI", "(Lnet/minecraft/item/ItemStack;II)V", At("RETURN"))
	fun leaveSlot() = Minecraft189ItemGlint.leaveSlot()

	@JvmStatic
	@Inject("renderEffect", "(Lnet/minecraft/client/resources/model/IBakedModel;)V", At("HEAD"), Effect.SKIP)
	fun drawGlint(renderer: Any, model: Any): Boolean = Minecraft189ItemGlint.draw(model as IBakedModel)
}
