package com.github.conditioner.artemis.build

import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

private const val DOWNLOAD_THREADS = 8
private const val ASSET_HOST = "https://resources.download.minecraft.net"

@DisableCachingByDefault(because = "It verifies the shared download cache on every run")
abstract class PrepareClientRuntime : DefaultTask() {
	@get:Internal
	abstract val cache: Property<MinecraftCache>

	@TaskAction
	fun prepare() {
		val cache = cache.get()
		val metadata = cache.readMetadata()
		val libraries = prepareLibraries(cache, metadata)
		prepareAssets(cache, metadata.child("assetIndex"))
		metadata.child("logging").child("client").child("file").downloadTo(cache.logging)
		cache.classpath.writeText((libraries + cache.client).joinToString("\n", postfix = "\n"))
	}

	private fun prepareLibraries(cache: MinecraftCache, metadata: JsonObject): List<File> {
		val artifacts =
			metadata
				.children("libraries")
				.filter { HostPlatform.allows(it) }
				.map { it.child("downloads") }
				.filter { "artifact" in it }
				.map { it.child("artifact") }
				.distinctBy { it.text("path") }
		return inParallel(artifacts) { it.downloadTo(cache.libraries.resolveSafely(it.text("path"))) }
	}

	private fun prepareAssets(cache: MinecraftCache, descriptor: JsonObject) {
		val index = descriptor.downloadTo(cache.assets.resolveSafely("indexes/${descriptor.text("id")}.json"))
		val objects = readJson(index).child("objects")
		val hashes = objects.keys.map { objects.child(it).text("hash") }.distinct()
		logger.lifecycle("Checking ${hashes.size} Minecraft ${cache.version} assets")
		inParallel(hashes) { hash ->
			val path = "${hash.take(2)}/$hash"
			downloadVerified("$ASSET_HOST/$path", cache.assets.resolveSafely("objects/$path"), hash, "SHA-1")
		}
	}
}

private object HostPlatform {
	private val name =
		System.getProperty("os.name").lowercase().let {
			when {
				"mac" in it -> "osx"
				"win" in it -> "windows"
				else -> "linux"
			}
		}
	private val architecture =
		when (val name = System.getProperty("os.arch")) {
			"amd64" -> "x86_64"
			"arm64" -> "aarch64"
			else -> name
		}
	private val nativeClassifiers =
		mapOf(
			"osx" to "aarch64" to setOf("natives-macos-arm64"),
			"osx" to "x86_64" to setOf("natives-macos", "natives-macos-patch"),
			"linux" to "x86_64" to setOf("natives-linux"),
			"windows" to "x86_64" to setOf("natives-windows"),
			"windows" to "aarch64" to setOf("natives-windows-arm64"),
		)[name to architecture]
			.orEmpty()

	fun allows(library: JsonObject): Boolean {
		val classifier = library.text("name").split(':').getOrNull(3)
		if (classifier != null && classifier.startsWith("natives-") && classifier !in nativeClassifiers) return false
		if ("rules" !in library) return true
		return library.children("rules").lastOrNull(::matches)?.text("action") == "allow"
	}

	private fun matches(rule: JsonObject): Boolean {
		if ("os" !in rule) return true
		val os = rule.child("os")
		return (os["name"] ?: name) == name &&
			(os["arch"] as String?)?.toRegex()?.matches(architecture) != false &&
			(os["version"] as String?)?.toRegex()?.containsMatchIn(System.getProperty("os.version")) != false
	}
}

private fun File.resolveSafely(path: String): File {
	val target = resolve(path).normalize()
	if (!target.startsWith(normalize())) throw GradleException("Path escapes $this: $path")
	return target
}

private fun <T, R> inParallel(items: List<T>, action: (T) -> R): List<R> {
	val pool = Executors.newFixedThreadPool(DOWNLOAD_THREADS)
	try {
		return pool.invokeAll(items.map { Callable { action(it) } }).map { it.get() }
	} catch (failure: ExecutionException) {
		throw GradleException("Could not prepare Minecraft: ${failure.cause?.message}", failure.cause)
	} finally {
		pool.shutdownNow()
	}
}
