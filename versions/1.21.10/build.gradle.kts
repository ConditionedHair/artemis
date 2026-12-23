import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
	kotlin("jvm")
	id("com.gradleup.shadow")
}

repositories {
	maven("https://libraries.minecraft.net") { content { includeGroup("com.mojang") } }
	maven("https://maven.neoforged.net/releases") { content { includeModule("net.neoforged", "AutoRenamingTool") } }
}

val remapper = configurations.create("remapper") { isTransitive = false }
val gameLibraries = configurations.create("gameLibraries")
val gameCache = rootProject.layout.projectDirectory.dir(".cache/vanilla12110")
val descriptor = gameCache.file("1.21.10.json").asFile
val originalClient = gameCache.file("client.jar").asFile
val mappingFile = gameCache.file("client.txt").asFile
val namedClient = layout.buildDirectory.file("minecraft/client-named.jar")
val runtimeJar = layout.buildDirectory.file("minecraft/artemis-runtime.jar")
val patchedJar = layout.buildDirectory.file("minecraft/artemis-1.21.10.jar")

configurations.compileOnly { extendsFrom(gameLibraries) }

dependencies {
	implementation(project(":core"))
	compileOnly(files(namedClient))
	compileOnly("io.netty:netty-transport:4.1.118.Final")
	remapper("net.neoforged:AutoRenamingTool:2.0.18:all")
	gameLibraries("com.mojang:brigadier:1.3.10")
	gameLibraries("com.mojang:datafixerupper:8.0.16")
	gameLibraries("org.lwjgl:lwjgl-glfw:3.3.3")
	gameLibraries("org.lwjgl:lwjgl-opengl:3.3.3")
	gameLibraries("org.joml:joml:1.10.8")
}

val downloadMinecraft =
	tasks.register<Exec>("downloadMinecraft") {
		group = "development"
		description = "Download the checksum-verified official Minecraft 1.21.10 client and mappings."
		workingDir = rootDir
		commandLine(
			providers.gradleProperty("pythonExecutable").orElse("python3").get(),
			"tools/prepare_12110_inputs.py",
			gameCache.asFile.absolutePath,
		)
		inputs.files(rootProject.files("tools/prepare_12110_inputs.py", "tools/prepare_client.py"))
		outputs.files(descriptor, originalClient, mappingFile)
	}

fun JavaExec.remap(input: Provider<File>, output: Provider<RegularFile>, vararg options: String) {
	classpath = remapper
	mainClass = "net.neoforged.art.Main"
	inputs.files(input, mappingFile, gameLibraries)
	outputs.file(output)
	doFirst {
		output.get().asFile.parentFile.mkdirs()
		args("--input", input.get(), "--output", output.get().asFile, "--map", mappingFile, "--threads", "4")
		args(*options)
		gameLibraries.forEach { args("--lib", it) }
	}
}

val prepareMinecraft =
	tasks.register<JavaExec>("prepareMinecraft") {
		group = "development"
		description = "Prepare the Mojang-named Minecraft 1.21.10 compile-only JAR."
		dependsOn(downloadMinecraft)
		remap(provider { originalClient }, namedClient, "--reverse", "--strip-sigs")
	}

listOf("compileKotlin", "compileJava").forEach { tasks.named(it) { dependsOn(prepareMinecraft) } }

val shadowJar =
	tasks.named<ShadowJar>("shadowJar") {
		archiveClassifier = "named-all"
		relocate("kotlin", "com.github.conditioner.artemis.internal.kotlin")
		relocate("org.objectweb.asm", "com.github.conditioner.artemis.internal.asm")
		exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "module-info.class", "META-INF/versions/**")
	}

val remapRuntime =
	tasks.register<JavaExec>("remapRuntime") {
		group = "build"
		description = "Remap the bundled Artemis runtime to production names."
		dependsOn(shadowJar)
		inputs.files(namedClient)
		remap(shadowJar.flatMap { it.archiveFile }.map { it.asFile }, runtimeJar, "--lib", namedClient.get().asFile.path)
	}

tasks.register<JavaExec>("patchedClient") {
	group = "build"
	description = "Build a local patched 1.21.10 client. Do not redistribute this JAR."
	dependsOn(remapRuntime)
	classpath = sourceSets.main.get().runtimeClasspath
	mainClass = "com.github.conditioner.artemis.launch.PatchClient"
	inputs.files(originalClient, runtimeJar)
	outputs.file(patchedJar)
	doFirst { args(originalClient, runtimeJar.get().asFile, patchedJar.get().asFile) }
}

apply(from = "gradle/client.gradle.kts")
