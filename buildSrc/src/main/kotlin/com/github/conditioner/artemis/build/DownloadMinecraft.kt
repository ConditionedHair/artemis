package com.github.conditioner.artemis.build

import java.io.File
import org.gradle.api.DefaultTask
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFiles
import org.gradle.api.tasks.TaskAction

abstract class DownloadMinecraft : DefaultTask() {
	@get:Internal
	abstract val cache: Property<MinecraftCache>

	@get:Input
	abstract val metadataSha1: Property<String>

	@get:OutputFiles
	val downloads: List<File>
		get() = cache.get().run { listOf(metadata, client) }

	@TaskAction
	fun download() {
		val cache = cache.get()
		val sha1 = metadataSha1.get()
		downloadVerified(
			"https://piston-meta.mojang.com/v1/packages/$sha1/${cache.version}.json",
			cache.metadata,
			sha1,
			"SHA-1",
		)
		val downloads = cache.readMetadata().child("downloads")
		downloads.child("client").downloadTo(cache.client)
		if ("client_mappings" in downloads) downloads.child("client_mappings").downloadTo(cache.input("client.txt"))
	}
}

internal fun JsonObject.downloadTo(target: File): File = downloadVerified(text("url"), target, text("sha1"), "SHA-1")
