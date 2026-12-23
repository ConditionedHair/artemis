package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File

internal val clientMappings by lazy {
	System.getProperty("artemis.mappings")?.let { name ->
		require(name.matches(Regex("[A-Za-z0-9_.-]+"))) { "Invalid Artemis mapping name: $name" }
		Mappings(File("Artemis/mappings", "$name.txt"))
	}
}

internal val hookSymbols by lazy {
	RuntimeMappings.forHooks("/com/github/conditioner/artemis/mapping/obf-to-mcp.srg", clientMappings)
}

internal val injectors: List<Injector> by lazy {
	listOf(
		MinecraftInjector,
		GuiContainerInjector,
		EntityRendererInjector,
		GuiIngameInjector,
		GuiScreenInjector,
		MouseHelperInjector,
		EntityLivingBaseInjector,
		EntityInjector,
		RenderInjector,
		RendererLivingEntityInjector,
		GuiInventoryInjector,
		AbstractClientPlayerInjector,
		RenderEntityItemInjector,
		ItemRendererInjector,
		LayerArmorBaseInjector,
		GuiNewChatInjector,
		RenderGlobalInjector,
		RenderGlobalTerrainInjector,
		RenderGlobalCloudInjector,
		RenderChunkInjector,
		RenderManagerInjector,
		TileEntityRendererDispatcherInjector,
		EffectRendererInjector,
		ChunkRenderDispatcherInjector,
		AbstractResourcePackInjector,
		WorldRendererInjector,
		FontRendererInjector,
		GlStateManagerInjector,
		SoundHandlerInjector,
		ModelBakeryInjector,
		TextureMapInjector,
		GuiButtonInjector,
		GuiOptionSliderInjector,
		GuiSliderInjector,
		SoundSliderInjector,
		GuiButtonLanguageInjector,
		GuiLockIconButtonInjector,
		KeyEntryInjector,
		GuiControlsInjector,
		GuiTextFieldInjector,
		GuiIngameMenuInjector,
		GuiSlotInjector,
		GuiListExtendedInjector,
		WorldListInjector,
		ServerListEntryInjector,
		ResourcePackListEntryInjector,
		NextPageButtonInjector,
		GuiSelectWorldInjector,
		GuiMultiplayerInjector,
	)
}
