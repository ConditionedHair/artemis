import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.util.UUID
import groovy.json.JsonSlurper
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
	kotlin("jvm")
	id("com.gradleup.shadow")
}

repositories {
	mavenCentral()
	maven("https://libraries.minecraft.net") { content { includeGroup("com.mojang") } }
	maven("https://maven.neoforged.net/releases") { content { includeModule("net.neoforged", "AutoRenamingTool") } }
}

val remapper = configurations.create("remapper") { isTransitive = false }
val cache = rootProject.layout.projectDirectory.dir(".cache/vanilla12110")
val descriptor = cache.file("1.21.10.json")
val vanilla = cache.file("client.jar")
val mappings = cache.file("client.txt")
val namedGame = layout.buildDirectory.file("minecraft/client-named.jar")
val patchedGame = layout.buildDirectory.file("minecraft/artemis-1.21.10.jar")
val gameLibraries = configurations.create("gameLibraries")
configurations.compileOnly { extendsFrom(gameLibraries) }

dependencies {
	implementation(project(":core"))
	compileOnly(files(namedGame))
	// Connection extends Netty's handler; Netty is not obfuscated, so the remapper does not need it.
	compileOnly("io.netty:netty-transport:4.1.118.Final")
	remapper("net.neoforged:AutoRenamingTool:2.0.18:all")
	gameLibraries("com.mojang:brigadier:1.3.10")
	gameLibraries("com.mojang:datafixerupper:8.0.16")
	gameLibraries("org.lwjgl:lwjgl-glfw:3.3.3")
	gameLibraries("org.lwjgl:lwjgl-opengl:3.3.3")
	gameLibraries("org.joml:joml:1.10.8")
}

java {
	sourceCompatibility = JavaVersion.VERSION_21
	targetCompatibility = JavaVersion.VERSION_21
}

kotlin.compilerOptions {
	jvmTarget = JvmTarget.JVM_21
	freeCompilerArgs.add("-Xjdk-release=21")
}

tasks.withType<JavaCompile>().configureEach { options.release = 21 }

val fetchMinecraft = tasks.register<Exec>("fetchMinecraft") {
	workingDir = rootDir
	commandLine("python3", "tools/prepare_12110_inputs.py", cache.asFile.absolutePath)
	inputs.files(rootProject.file("tools/prepare_12110_inputs.py"), rootProject.file("tools/prepare_client.py"))
	outputs.files(descriptor, vanilla, mappings)
}

val prepareMinecraft = tasks.register<JavaExec>("prepareMinecraft") {
	dependsOn(fetchMinecraft)
	classpath = remapper
	mainClass = "net.neoforged.art.Main"
	inputs.files(vanilla, mappings, gameLibraries)
	outputs.file(namedGame)
	doFirst {
		val output = namedGame.get().asFile
		output.parentFile.mkdirs()
		args("--input", vanilla.asFile, "--output", output, "--map", mappings.asFile, "--reverse", "--strip-sigs", "--threads", "4")
		gameLibraries.forEach { args("--lib", it) }
	}
}

tasks.named("compileKotlin") { dependsOn(prepareMinecraft) }
tasks.named("compileJava") { dependsOn(prepareMinecraft) }

val shadowJar = tasks.named<ShadowJar>("shadowJar") {
	archiveClassifier = "named-all"
	relocate("kotlin", "com.github.conditioner.artemis.internal.kotlin")
	relocate("org.objectweb.asm", "com.github.conditioner.artemis.internal.asm")
	exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "module-info.class", "META-INF/versions/**")
}

val runtimeJar = layout.buildDirectory.file("minecraft/artemis-runtime.jar")
val remapRuntime = tasks.register<JavaExec>("remapRuntime") {
	dependsOn(shadowJar)
	val namedRuntime = shadowJar.flatMap { it.archiveFile }
	classpath = remapper
	mainClass = "net.neoforged.art.Main"
	inputs.files(namedRuntime, namedGame, mappings, gameLibraries)
	outputs.file(runtimeJar)
	doFirst {
		args("--input", namedRuntime.get().asFile, "--output", runtimeJar.get().asFile,
			"--map", mappings.asFile, "--lib", namedGame.get().asFile, "--threads", "4")
		gameLibraries.forEach { args("--lib", it) }
	}
}

val patchedClient = tasks.register<JavaExec>("patchedClient") {
	group = "build"
	description = "Build a local patched 1.21.10 client. Do not redistribute this JAR."
	dependsOn(remapRuntime)
	classpath = sourceSets.main.get().runtimeClasspath
	mainClass = "com.github.conditioner.artemis.platform.minecraft12110.injector.PatchClient"
	inputs.files(vanilla, runtimeJar)
	outputs.file(patchedGame)
	doFirst { args(vanilla.asFile, runtimeJar.get().asFile, patchedGame.get().asFile) }
}

val devRuntime = cache.dir("dev-runtime")
val devGameDir = cache.dir("dev-game")
val python = providers.gradleProperty("pythonExecutable").orElse("python3")
val prepareClientRuntime = tasks.register<Exec>("prepareClientRuntime") {
	dependsOn(fetchMinecraft)
	workingDir = rootDir
	doFirst {
		commandLine(python.get(), "tools/prepare_12110_runtime.py", descriptor.asFile, devRuntime.asFile, System.getProperty("os.arch"))
	}
}

tasks.register<JavaExec>("runClient") {
	group = "application"
	description = "Launch the patched vanilla 1.21.10 development client offline."
	dependsOn(patchedClient, prepareClientRuntime)
	mainClass = "net.minecraft.client.main.Main"
	workingDir(devGameDir)
	if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
	doFirst {
		devGameDir.asFile.mkdirs()
		classpath = files(patchedGame, devRuntime.file("classpath.txt").asFile.readLines().filter { it.isNotBlank() })
		val metadata = JsonSlurper().parse(descriptor.asFile) as Map<*, *>
		val assetIndex = (metadata["assetIndex"] as Map<*, *>)["id"] as String
		val username = providers.gradleProperty("clientUsername").orElse("ArtemisDev").get()
		require(Regex("[A-Za-z0-9_]{1,16}").matches(username)) { "Invalid clientUsername: $username" }
		val uuid = UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(Charsets.UTF_8))
		args(
			"--username", username, "--uuid", uuid.toString(), "--accessToken", "0",
			"--version", "artemis-1.21.10", "--versionType", "Artemis dev",
			"--gameDir", devGameDir.asFile, "--assetsDir", devRuntime.dir("assets").asFile,
			"--assetIndex", assetIndex,
		)
	}
}

val minecraftDir = providers.gradleProperty("minecraftDir")
tasks.register<Exec>("installClientProfile") {
	group = "application"
	description = "Install the local patched version into an explicit Minecraft launcher directory."
	dependsOn(patchedClient)
	workingDir = rootDir
	doFirst {
		val directory = minecraftDir.orNull ?: error("Specify -PminecraftDir=/absolute/path/to/.minecraft")
		commandLine("python3", "tools/install_12110_profile.py", "--minecraft-dir", directory,
			"--version-json", descriptor.asFile, "--patched-jar", patchedGame.get().asFile)
	}
}
