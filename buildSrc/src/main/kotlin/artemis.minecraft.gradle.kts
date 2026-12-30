import com.github.conditioner.artemis.build.DEV_LOGIN
import com.github.conditioner.artemis.build.DownloadMinecraft
import com.github.conditioner.artemis.build.MinecraftExtension
import com.github.conditioner.artemis.build.PrepareClientRuntime
import com.github.conditioner.artemis.build.RemapJar
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
	id("org.jetbrains.kotlin.jvm")
	id("com.gradleup.shadow")
}

val minecraft = extensions.create<MinecraftExtension>("minecraft")
val cache = minecraft.cache

repositories {
	maven("https://libraries.minecraft.net") { content { listOf("com.mojang", "net.minecraft").forEach(::includeGroup) } }
	maven("https://maven.covers1624.net") { content { includeModule("net.covers1624", "DevLogin") } }
}

val devLogin = configurations.create("devLogin") { isTransitive = false }

val downloadMinecraft =
	tasks.register<DownloadMinecraft>("downloadMinecraft") {
		cache = minecraft.cache
		metadataSha1 = minecraft.metadataSha1
	}

val prepareMappings =
	tasks.register("prepareMappings") {
		dependsOn(downloadMinecraft)
		inputs.file(cache.client)
		outputs.file(cache.mappings)
	}

val prepareMinecraft =
	tasks.register<RemapJar>("prepareMinecraft") {
		dependsOn(downloadMinecraft, prepareMappings)
		input = cache.client
		mappings = cache.mappings
		from = "official"
		to = "named"
		output = cache.namedClient
	}

dependencies {
	implementation(project(":core"))
	compileOnly("net.fabricmc:sponge-mixin:0.17.5+mixin.0.8.7")
	compileOnly(files(prepareMinecraft))
	devLogin(DEV_LOGIN)
}

tasks.jar { archiveClassifier = "dev" }
tasks.shadowJar { enabled = false }

val namedJar =
	tasks.register<ShadowJar>("namedJar") {
		from(sourceSets.main.get().output)
		archiveClassifier = "named"
		relocate("kotlin", "com.github.conditioner.artemis.internal.kotlin")
	}

val gameJar =
	tasks.register<RemapJar>("gameJar") {
		to = "official"
		output = layout.buildDirectory.file("game/${project.name}.jar")
	}

tasks.withType<RemapJar>().named { it != "prepareMinecraft" }.configureEach {
	dependsOn(prepareMappings)
	input = namedJar.flatMap { it.archiveFile }
	mappings = cache.mappings
	libraries.from(configurations.compileClasspath)
	from = "named"
}

configurations.create("gameJars") { isCanBeResolved = false }

artifacts { add("gameJars", gameJar.flatMap { it.output }) }

tasks.register<PrepareClientRuntime>("prepareClientRuntime") {
	dependsOn(downloadMinecraft)
	cache = minecraft.cache
}
