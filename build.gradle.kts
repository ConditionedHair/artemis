plugins {
	base
	kotlin("jvm") version "2.4.21" apply false
	id("com.gradleup.shadow") version "9.6.1" apply false
}

allprojects {
	group = "com.github.conditioner"
	version = "1.0.0"
}

val kotlinFormatter = configurations.create("kotlinFormatter") {
	attributes {
		attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
		attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
	}
}
repositories { mavenCentral() }
dependencies { kotlinFormatter("com.pinterest.ktlint:ktlint-cli:1.7.1") }

val kotlinSources =
	fileTree("core") { include("**/*.kt", "**/*.gradle.kts"); exclude("build/**") } +
		fileTree("versions") { include("**/*.kt", "**/*.gradle.kts"); exclude("**/build/**") } +
		fileTree("gradle") { include("**/*.gradle.kts") } +
		files("build.gradle.kts", "settings.gradle.kts")

for ((name, format) in listOf("formatKotlin" to true, "checkKotlinFormat" to false)) {
	tasks.register<JavaExec>(name) {
		description = "Format Kotlin"
		group = if (format) "formatting" else "verification"
		classpath = kotlinFormatter
		mainClass = "com.pinterest.ktlint.Main"
		doFirst {
			setArgs((if (format) listOf("--format") else emptyList()) + kotlinSources.files.sorted().map { it.path })
		}
	}
}

tasks.assemble { dependsOn(":core:assemble", ":versions:1.8.9:assemble") }
tasks.check { dependsOn(":core:check", ":versions:1.8.9:check", "checkKotlinFormat") }
