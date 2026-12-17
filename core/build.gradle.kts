import java.util.zip.ZipFile
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
	kotlin("jvm")
	`java-library`
}

repositories { mavenCentral() }

dependencies {
	api("org.ow2.asm:asm:9.11.1")
	api("org.ow2.asm:asm-tree:9.11.1")
	api("org.ow2.asm:asm-commons:9.11.1")
	implementation("com.cedarsoftware:json-io:4.118.0")
	testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }

java {
	sourceCompatibility = JavaVersion.VERSION_1_8
	targetCompatibility = JavaVersion.VERSION_1_8
}
kotlin {
	compilerOptions {
		jvmTarget = JvmTarget.JVM_1_8
		jvmDefault = JvmDefaultMode.ENABLE
		freeCompilerArgs.add("-Xjdk-release=8")
	}
}
tasks.withType<JavaCompile>().configureEach {
	options.release = 8
	options.encoding = "UTF-8"
}
val verifyCoreDependencies = tasks.register("verifyCoreDependencies") {
	group = "verification"
	description = "Reject game libraries and version projects on core's compile classpath."
	val classpath = configurations.compileClasspath
	inputs.files(classpath)
	doLast {
		for (component in classpath.get().incoming.resolutionResult.allComponents) {
			val id = component.id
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

tasks.withType<AbstractArchiveTask>().configureEach {
	isPreserveFileTimestamps = false
	isReproducibleFileOrder = true
}
