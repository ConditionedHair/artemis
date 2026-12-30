package com.github.conditioner.artemis.build

import net.fabricmc.tinyremapper.NonClassCopyMode
import net.fabricmc.tinyremapper.OutputConsumerPath
import net.fabricmc.tinyremapper.TinyRemapper
import net.fabricmc.tinyremapper.TinyUtils
import net.fabricmc.tinyremapper.extension.mixin.MixinExtension
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class RemapJar : DefaultTask() {
	@get:InputFile
	@get:PathSensitive(PathSensitivity.NONE)
	abstract val input: RegularFileProperty

	@get:InputFile
	@get:PathSensitive(PathSensitivity.NONE)
	abstract val mappings: RegularFileProperty

	@get:Classpath
	abstract val libraries: ConfigurableFileCollection

	@get:Input
	abstract val from: Property<String>

	@get:Input
	abstract val to: Property<String>

	@get:OutputFile
	abstract val output: RegularFileProperty

	@TaskAction
	fun remap() {
		val source = input.get().asFile.toPath()
		val target = output.get().asFile
		target.parentFile.mkdirs()
		target.delete()
		val remapper =
			TinyRemapper
				.newRemapper()
				.withMappings(TinyUtils.createTinyMappingProvider(mappings.get().asFile.toPath(), from.get(), to.get()))
				.extension(MixinExtension())
				.build()
		try {
			OutputConsumerPath.Builder(target.toPath()).assumeArchive(true).build().use { consumer ->
				remapper.readInputs(source)
				remapper.readClassPath(*libraries.files.filter { it.exists() }.map { it.toPath() }.toTypedArray())
				consumer.addNonClassFiles(source, NonClassCopyMode.FIX_META_INF, remapper)
				remapper.apply(consumer)
			}
		} finally {
			remapper.finish()
		}
	}
}
