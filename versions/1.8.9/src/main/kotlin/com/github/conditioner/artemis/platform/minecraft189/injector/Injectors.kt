package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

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
	buildList {
		add(MinecraftInjector)
		addAll(
			listOf(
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
			)
		)
	}
}

internal fun Injector.callback(name: String, desc: String) =
	MethodInsnNode(INVOKESTATIC, Type.getInternalName(javaClass), name, desc, false)

internal fun Injector.hasCallback(method: MethodNode, callback: String): Boolean {
	val owner = Type.getInternalName(javaClass)
	return method.instructions.any { it is MethodInsnNode && it.owner == owner && it.name == callback }
}
