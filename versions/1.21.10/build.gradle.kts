import com.github.conditioner.artemis.build.RemapJar
import com.github.conditioner.artemis.build.downloadVerified
import com.github.conditioner.artemis.build.writeMojangTinyMappings

plugins {
	id("artemis.minecraft")
}

val gameLibraries = configurations.create("gameLibraries")
val fabricLoader = configurations.create("fabricLoader")
val cache = minecraft.cache

configurations.compileOnly { extendsFrom(gameLibraries) }

dependencies {
	compileOnly("io.netty:netty-transport:4.1.118.Final")
	gameLibraries("com.mojang:brigadier:1.3.10")
	gameLibraries("com.mojang:datafixerupper:8.0.16")
	gameLibraries("org.lwjgl:lwjgl-glfw:3.3.3")
	gameLibraries("org.lwjgl:lwjgl-opengl:3.3.3")
	gameLibraries("org.joml:joml:1.10.8")
	fabricLoader(project(":agent", "fabricRuntime"))
}

tasks.prepareMappings {
	doLast {
		val intermediary =
			downloadVerified(
				"https://maven.fabricmc.net/net/fabricmc/intermediary/1.21.10/intermediary-1.21.10-v2.jar",
				cache.input("intermediary.jar"),
				"3e62afb37aded204166ffdc23ec2eea86f5e9119f11c89d670fa7dd44e00369e",
			)
		writeMojangTinyMappings(cache.input("client.txt"), intermediary, cache.mappings)
	}
}

tasks.prepareMinecraft { libraries.from(gameLibraries) }

val fabricJar =
	tasks.register<RemapJar>("fabricJar") {
		to = "intermediary"
		output = layout.buildDirectory.file("game/1.21.10-fabric.jar")
	}

artifacts { add("gameJars", fabricJar.flatMap { it.output }) }

fun JavaExec.useModernRuntime() {
	val shaderLogFilter = layout.projectDirectory.file("client/log4j2.xml")
	inputs.file(shaderLogFilter)
	javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
	jvmArgs("-Dlog4j.configurationFile=classpath:log4j2.xml,$shaderLogFilter")
	args("--versionType", "Artemis dev")
	if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
}

minecraft {
	metadataSha1 = "922b73bf70b2c48275524f8e92afbd089e4d08d8"
	client(loader = null, "net.minecraft.client.main.Main") { useModernRuntime() }
	client("Fabric", "net.fabricmc.loader.impl.launch.knot.KnotClient") {
		useModernRuntime()
		classpath = classpath.filter { !it.name.startsWith("asm-") } + fabricLoader
	}
}
