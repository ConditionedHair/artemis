package com.github.conditioner.artemis.platform.minecraft189.injector

internal fun minecraft189Injectors() =
	listOf(
		MinecraftInjector(),
		GuiContainerInjector(),
		EntityRendererInjector(),
		GuiIngameInjector(),
		GuiScreenInjector(),
		MouseHelperInjector(),
		EntityLivingBaseInjector(),
		EntityInjector(),
		RenderInjector(),
		RendererLivingEntityInjector(),
		GuiInventoryInjector(),
		RenderEntityItemInjector(),
		ItemRendererInjector(),
		LayerArmorBaseInjector(),
		GuiNewChatInjector(),
	)
