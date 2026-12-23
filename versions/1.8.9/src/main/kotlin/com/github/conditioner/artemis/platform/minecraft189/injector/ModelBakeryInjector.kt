package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.LoadingStage
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash

@Hook("net/minecraft/client/resources/model/ModelBakery")
internal object ModelBakeryInjector : Injector() {
	@JvmStatic
	@Inject("getModelBlockDefinition", "(Lnet/minecraft/util/ResourceLocation;)Lnet/minecraft/client/renderer/block/model/ModelBlockDefinition;", At("HEAD"))
	fun onBlockState() = Minecraft189Splash.advance(LoadingStage.BLOCK_STATES)

	@JvmStatic
	@Inject("loadModel", "(Lnet/minecraft/util/ResourceLocation;)Lnet/minecraft/client/renderer/block/model/ModelBlock;", At("HEAD"))
	fun onModel() = Minecraft189Splash.advance(LoadingStage.MODELS)

	@JvmStatic
	@Inject("makeItemModel", "(Lnet/minecraft/client/renderer/block/model/ModelBlock;)Lnet/minecraft/client/renderer/block/model/ModelBlock;", At("HEAD"))
	fun onItemModel() = Minecraft189Splash.advance(LoadingStage.ITEM_MODELS)

	@JvmStatic
	@Inject("bakeModel", "(Lnet/minecraft/client/renderer/block/model/ModelBlock;Lnet/minecraft/client/resources/model/ModelRotation;Z)Lnet/minecraft/client/resources/model/IBakedModel;", At("HEAD"))
	fun onBake() = Minecraft189Splash.advance(LoadingStage.BAKING)
}
