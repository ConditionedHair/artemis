package com.github.conditioner.artemis.build

import groovy.json.JsonSlurper
import java.io.File
import org.gradle.api.Project
import org.gradle.api.file.FileCollection

class MinecraftCache(root: File, val version: String) {
	private val shared = root.resolve(".cache/minecraft")
	private val directory = shared.resolve(version)
	val gameDirectory = root.resolve(".cache/run/$version")
	val assets = shared.resolve("assets")
	val libraries = shared.resolve("libraries")
	val metadata = directory.resolve("metadata.json")
	val client = directory.resolve("client.jar")
	val namedClient = directory.resolve("client-named.jar")
	val mappings = directory.resolve("mappings.tiny")
	val classpath = directory.resolve("classpath.txt")
	val logging = directory.resolve("log4j2.xml")
	val sources = directory.resolve("sources")

	fun input(name: String): File = directory.resolve("inputs/$name")

	fun readMetadata(): JsonObject = readJson(metadata)
}

typealias JsonObject = Map<String, Any?>

@Suppress("UNCHECKED_CAST")
fun JsonObject.child(name: String): JsonObject = getValue(name) as JsonObject

fun JsonObject.text(name: String): String = getValue(name) as String

@Suppress("UNCHECKED_CAST")
fun JsonObject.children(name: String): List<JsonObject> = (this[name] as List<JsonObject>?).orEmpty()

@Suppress("UNCHECKED_CAST")
fun readJson(file: File): JsonObject = JsonSlurper().parse(file) as JsonObject

fun Project.minecraftCache(version: String) = MinecraftCache(rootDir, version)

fun Project.minecraftClasspath(version: String): FileCollection {
	val list = minecraftCache(version).classpath
	return files(provider { if (list.isFile) list.readLines().filter(String::isNotBlank) else emptyList() })
}

fun Project.optifineJar(): File =
	rootProject.file(providers.gradleProperty("optifineJar").getOrElse(".cache/OptiFine_1.8.9_HD_U_M5.jar"))
