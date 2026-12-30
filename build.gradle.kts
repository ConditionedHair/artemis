import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
	base
}

val javaReleases =
	mapOf(":agent" to 8, ":core" to 8, ":versions:1.8.9" to 8, ":versions:1.21.10" to 21)

allprojects {
	group = "com.github.conditioner"
	version = "1.0.0"
	repositories {
		mavenCentral()
		maven("https://maven.fabricmc.net") { content { includeGroup("net.fabricmc") } }
	}
}

subprojects {
	val javaRelease = javaReleases[path] ?: return@subprojects
	pluginManager.withPlugin("java") {
		extensions.configure<JavaPluginExtension> {
			sourceCompatibility = JavaVersion.toVersion(javaRelease)
			targetCompatibility = JavaVersion.toVersion(javaRelease)
		}
		tasks.withType<JavaCompile>().configureEach {
			options.release = javaRelease
			options.encoding = "UTF-8"
		}
		tasks.withType<AbstractArchiveTask>().configureEach {
			isPreserveFileTimestamps = false
			isReproducibleFileOrder = true
		}
	}
	pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
		extensions.configure<KotlinJvmProjectExtension> {
			compilerOptions {
				jvmTarget = JvmTarget.fromTarget(JavaVersion.toVersion(javaRelease).toString())
				freeCompilerArgs.add("-Xjdk-release=$javaRelease")
			}
		}
	}
}

val kotlinFormatter =
	configurations.create("kotlinFormatter") {
		attributes {
			attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
			attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
		}
	}

dependencies { kotlinFormatter("com.pinterest.ktlint:ktlint-cli:1.7.1") }

val kotlinSources =
	fileTree(projectDir) {
		include("*.gradle.kts")
		listOf("agent", "buildSrc", "core", "versions").forEach { include("$it/**/*.kt", "$it/**/*.gradle.kts") }
		exclude("*/build/**", "versions/*/build/**")
	}

fun registerFormatter(name: String, group: String, description: String, vararg options: String) =
	tasks.register<JavaExec>(name) {
		this.group = group
		this.description = description
		classpath = kotlinFormatter
		mainClass = "com.pinterest.ktlint.Main"
		doFirst { setArgs(options.toList() + kotlinSources.files.sorted().map { it.path }) }
	}

registerFormatter("formatKotlin", "formatting", "Format Kotlin sources and Gradle scripts.", "--format")
val checkKotlinFormat =
	registerFormatter("checkKotlinFormat", "verification", "Check the format of Kotlin sources and Gradle scripts.")

tasks.check { dependsOn(checkKotlinFormat) }
