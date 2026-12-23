package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.RuntimeMappings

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
		LoadingOverlayInjector,
		AbstractButtonInjector,
		AbstractSliderButtonInjector,
		CheckboxInjector,
		CenteredIconInjector,
		LockIconButtonInjector,
		EditBoxInjector,
		KeyEntryInjector,
		PauseScreenInjector,
		AbstractScrollAreaInjector,
		AbstractSelectionListInjector,
		WorldListEntryInjector,
		OnlineServerEntryInjector,
		NetworkServerEntryInjector,
		PackEntryInjector,
		TabButtonInjector,
		TabNavigationBarInjector,
		TooltipRenderUtilInjector,
		SuggestionsListInjector,
		CommandSuggestionsInjector,
		PageButtonInjector,
		ButtonInjector,
	)
}
