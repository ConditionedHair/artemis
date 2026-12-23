import java.util.zip.ZipFile
import org.gradle.api.artifacts.component.ProjectComponentIdentifier

plugins {
	kotlin("jvm")
	`java-library`
}

dependencies {
	api("org.ow2.asm:asm:9.11.1")
	api("org.ow2.asm:asm-tree:9.11.1")
	api("org.ow2.asm:asm-commons:9.11.1")
	implementation("com.cedarsoftware:json-io:4.118.0")
}

val verifyCoreDependencies = tasks.register("verifyCoreDependencies") {
	group = "verification"
	description = "Reject game libraries and version projects on core's compile classpath."
	val classpath = configurations.compileClasspath
	inputs.files(classpath)
	doLast {
		for (id in classpath.get().incoming.resolutionResult.allComponents.map { it.id }) {
			check(id !is ProjectComponentIdentifier || !id.projectPath.startsWith(":versions")) {
				"Core cannot depend on a version project: $id"
			}
		}
		for (file in classpath.get().files.filter { it.extension == "jar" }) {
			ZipFile(file).use { jar ->
				check(jar.entries().asSequence().none { entry ->
					listOf("net/minecraft/", "org/lwjgl/", "com/mojang/").any(entry.name::startsWith)
				}) { "Core cannot depend on a Minecraft/native game library: $file" }
			}
		}
	}
}
tasks.check { dependsOn(verifyCoreDependencies) }
