package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.InjectionEngine
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.io.File
import net.minecraft.launchwrapper.IClassTransformer

/** Game-loader adapter. It never loads a Minecraft class to inspect or patch it. */
class ArtemisClassTransformer : IClassTransformer {
	private val engine = minecraft189HookSymbols.let { symbols ->
		val startup = listOf(
			ClientStartupInjector(), MinecraftSplashInjector(symbols), TextureMapSplashInjector(),
			ModelBakerySplashInjector(), ResourceManagerSplashInjector(),
		)
		val window = if (System.getProperty("os.name").startsWith("Mac", ignoreCase = true)) {
			listOf(OptiFineWindowInjector())
		} else emptyList()
		InjectionEngine(buildList {
			addAll(startup)
			addAll(window)
			addAll(minecraft189Injectors())
		}, symbols)
	}

	override fun transform(name: String?, transformedName: String?, basicClass: ByteArray?): ByteArray? =
		if (name == null || basicClass == null) basicClass else engine.apply(name, basicClass)
}

internal val minecraft189HookSymbols by lazy {
	RuntimeMappings.forHooks("/com/github/conditioner/artemis/mapping/obf-to-mcp.srg", clientMappings)
}

private val clientMappings by lazy {
	System.getProperty("artemis.mappings")?.let { name ->
		require(name.matches(Regex("[A-Za-z0-9_.-]+"))) { "Invalid Artemis mapping name: $name" }
		Mappings(File("Artemis/mappings", "$name.txt"))
	}
}

@Hook("net/minecraft/client/Minecraft")
class ClientStartupInjector : Injector() {
	companion object {
		@Inject(name = "run", at = At("HEAD"))
		@JvmStatic
		fun initializeClient() {
			ArtemisClient.initialize("1.8.9", clientMappings)
		}
	}
}
