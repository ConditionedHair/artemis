import java.security.MessageDigest

plugins {
	kotlin("jvm")
	application
}

val devLogin = configurations.create("devLogin") { isTransitive = false }

repositories {
	maven("https://maven.covers1624.net") { content { includeModule("net.covers1624", "DevLogin") } }
}

dependencies {
	implementation(project(":core"))
	implementation("com.google.code.gson:gson:2.11.0")
	add(devLogin.name, "net.covers1624:DevLogin:${providers.gradleProperty("DEVLOGIN_VERSION").get()}")
}

application { mainClass = "com.github.conditioner.artemis.launcher.LauncherKt" }

tasks.named<JavaExec>("run") {
	description = "Open the Artemis launcher."
	val expected = providers.gradleProperty("DEVLOGIN_SHA256").get()
	classpath += devLogin
	workingDir = rootDir
	systemProperty("artemis.root", rootDir.absolutePath)
	doFirst {
		val digest = MessageDigest.getInstance("SHA-256").digest(devLogin.singleFile.readBytes())
		val actual = digest.joinToString("") { "%02x".format(it) }
		check(actual == expected) { "DevLogin checksum mismatch: expected $expected, got $actual" }
	}
}

listOf("startScripts", "distTar", "distZip", "installDist").forEach { tasks.named(it) { enabled = false } }
