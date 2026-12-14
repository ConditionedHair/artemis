package com.github.conditioner.artemis.launch

import java.io.File
import net.minecraft.launchwrapper.ITweaker
import net.minecraft.launchwrapper.Launch
import net.minecraft.launchwrapper.LaunchClassLoader

/** LaunchWrapper loads this package in the parent; only the game loader loads the client. */
class ArtemisTweaker : ITweaker {
	private var arguments = emptyArray<String>()

	override fun acceptOptions(args: List<String>, gameDir: File?, assetsDir: File?, profile: String?) {
		arguments = buildList {
			addAll(args)
			gameDir?.let { addAll(listOf("--gameDir", it.absolutePath)) }
			assetsDir?.let { addAll(listOf("--assetsDir", it.absolutePath)) }
			profile?.let { addAll(listOf("--version", it)) }
		}.toTypedArray()
	}

	override fun injectIntoClassLoader(classLoader: LaunchClassLoader) {
		classLoader.addTransformerExclusion("com.github.conditioner.artemis.")
		val adapter = "com.github.conditioner.artemis.platform.minecraft189.injector.ArtemisClassTransformer"
		classLoader.registerTransformer(adapter)
		check(classLoader.transformers.any { it.javaClass.name == adapter }) {
			"Artemis could not register its class transformer"
		}
	}

	override fun getLaunchTarget() = "net.minecraft.client.main.Main"

	override fun getLaunchArguments(): Array<String> =
		if ((Launch.blackboard["ArgumentList"] as? List<*>)?.isNotEmpty() == true) emptyArray()
		else arguments
}
