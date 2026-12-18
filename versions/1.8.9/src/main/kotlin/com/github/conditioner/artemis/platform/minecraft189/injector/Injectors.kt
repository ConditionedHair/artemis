package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Optional client mappings from `-Dartemis.mappings=name`, read from `Artemis/mappings/name.txt`. */
internal val clientMappings by lazy {
	System.getProperty("artemis.mappings")?.let { name ->
		require(name.matches(Regex("[A-Za-z0-9_.-]+"))) { "Invalid Artemis mapping name: $name" }
		Mappings(File("Artemis/mappings", "$name.txt"))
	}
}

/** MCP names used by the injectors, resolved to the runtime names of the loaded client. */
internal val hookSymbols by lazy {
	RuntimeMappings.forHooks("/com/github/conditioner/artemis/mapping/obf-to-mcp.srg", clientMappings)
}

/** Every 1.8.9 injector, applied in this order. */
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
			)
		)
	}
}

/** A call to one of this injector's own `@JvmStatic` callbacks. */
internal fun Injector.callback(name: String, desc: String) =
	MethodInsnNode(INVOKESTATIC, Type.getInternalName(javaClass), name, desc, false)

/** True once [method] already calls this injector's [callback], so a repeated edit is skipped. */
internal fun Injector.hasCallback(method: MethodNode, callback: String): Boolean {
	val owner = Type.getInternalName(javaClass)
	return method.instructions.any { it is MethodInsnNode && it.owner == owner && it.name == callback }
}
