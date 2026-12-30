package com.github.conditioner.artemis.build

import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.api.tasks.JavaExec
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider

abstract class MinecraftExtension @Inject constructor(private val project: Project) {
	val cache: MinecraftCache = project.minecraftCache(project.name)

	abstract val metadataSha1: Property<String>

	fun client(loader: String?, entryPoint: String, configure: JavaExec.() -> Unit = {}) {
		registerClient(loader, entryPoint, configure, offline = false)
		registerClient(loader, entryPoint, configure, offline = true)
	}

	private fun registerClient(loader: String?, entryPoint: String, configure: JavaExec.() -> Unit, offline: Boolean) {
		val setup = listOfNotNull("Minecraft ${cache.version}", loader?.let { "with $it" }).joinToString(" ")
		val identity = if (offline) "offline" else "signed in with Microsoft"
		val name = "run${cache.version}${loader.orEmpty()}${if (offline) "Offline" else ""}"
		project.tasks.register<JavaExec>(name) {
			group = "minecraft"
			description = "Build Artemis and play $setup, $identity."
			dependsOn(":agent:agentJar", "prepareClientRuntime")
			val artemisJar = project.rootProject.layout.buildDirectory.file("libs/Artemis.jar").get().asFile
			val directory = cache.gameDirectory
			mainClass.set(entryPoint)
			classpath(project.minecraftClasspath(cache.version))
			workingDir(directory)
			debugOptions { host.set("127.0.0.1") }
			jvmArgs("-javaagent:$artemisJar=${cache.version}")
			args("--version", cache.version, "--gameDir", directory, "--assetsDir", cache.assets)
			argumentProviders.add(
				CommandLineArgumentProvider {
					listOf("--assetIndex", cache.readMetadata().child("assetIndex").text("id"))
				},
			)
			configure()
			if (offline) playOffline() else signInWithMicrosoft(project.configurations.getByName("devLogin"))
			doFirst { directory.mkdirs() }
		}
	}
}
