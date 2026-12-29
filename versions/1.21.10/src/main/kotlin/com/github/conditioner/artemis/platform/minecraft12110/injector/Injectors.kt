package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.RuntimeMappings

internal const val GUI_GRAPHICS = "net/minecraft/client/gui/GuiGraphics"

internal val hookSymbols by lazy { RuntimeMappings.forHooks("/mappings/12110-hooks.srg") }

internal val injectors: List<Injector> by lazy {
	listOf(
		MinecraftInjector,
		GameRendererInjector,
		KeyboardHandlerInjector,
		AbstractContainerScreenInjector,
		MouseHandlerInjector,
		LivingEntityInjector,
		MultiPlayerGameModeInjector,
		KeyboardInputInjector,
		ChatComponentInjector,
		LivingEntityRendererInjector,
		EntityRendererInjector,
		InventoryScreenInjector,
		NameTagStorageInjector,
		NameTagFeatureRendererInjector,
		LevelRendererInjector,
		EntityRenderDispatcherInjector,
		BlockEntityRenderDispatcherInjector,
		VertexSortingInjector,
		AbstractClientPlayerInjector,
		CapeLayerInjector,
		CubeDefinitionInjector,
		ModelFeatureRendererInjector,
		AvatarRendererInjector,
		PlayerSkinRenderCacheInjector,
		SkinTextureDownloaderInjector,
		ReloadableTextureInjector,
		LoadingOverlayInjector,
	)
}
