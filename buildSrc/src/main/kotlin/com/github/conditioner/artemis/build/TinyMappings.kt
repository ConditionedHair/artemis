package com.github.conditioner.artemis.build

import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile
import net.fabricmc.mappingio.MappingReader
import net.fabricmc.mappingio.MappingWriter
import net.fabricmc.mappingio.adapter.MappingNsRenamer
import net.fabricmc.mappingio.adapter.MappingSourceNsSwitch
import net.fabricmc.mappingio.format.MappingFormat
import net.fabricmc.mappingio.tree.MemoryMappingTree
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Opcodes

fun writeMcpTinyMappings(srg: File, names: File, client: File, output: File) {
	val tree = MemoryMappingTree()
	MappingReader.read(
		StringReader(nameMembers(srg, readMcpNames(names))),
		MappingFormat.SRG_FILE,
		MappingNsRenamer(tree, mapOf("source" to "official", "target" to "named")),
	)
	val descriptors = fieldDescriptors(client)
	for (owner in tree.classes) {
		for (field in owner.fields.toList()) {
			field.setSrcDesc(descriptors["${owner.srcName}/${field.srcName}"] ?: continue)
		}
	}
	tree.write(output)
}

fun writeMojangTinyMappings(proguard: File, intermediary: File, output: File) {
	val tree = MemoryMappingTree()
	MappingReader.read(
		proguard.toPath(),
		MappingFormat.PROGUARD_FILE,
		MappingNsRenamer(MappingSourceNsSwitch(tree, "official"), mapOf("source" to "named", "target" to "official")),
	)
	ZipFile(intermediary).use { zip ->
		zip.getInputStream(zip.getEntry("mappings/mappings.tiny")).bufferedReader().use { MappingReader.read(it, tree) }
	}
	tree.write(output)
}

private fun readMcpNames(names: File): Map<String, String> =
	ZipFile(names).use { zip ->
		listOf("fields.csv", "methods.csv").flatMap { zip.readLines(it).drop(1) }.associate { line ->
			val (searge, name) = line.split(',', limit = 3)
			searge to name
		}
	}

private fun nameMembers(srg: File, names: Map<String, String>): String =
	ZipFile(srg).use { it.readLines("joined.srg") }.joinToString("\n", postfix = "\n") { line ->
		val parts = line.split(' ').toMutableList()
		val index = mapOf("FD:" to 2, "MD:" to 3)[parts[0]] ?: return@joinToString line
		val member = parts[index].substringAfterLast('/')
		parts[index] = parts[index].removeSuffix(member) + names.getOrDefault(member, member)
		parts.joinToString(" ")
	}

private fun ZipFile.readLines(entry: String): List<String> =
	getInputStream(getEntry(entry)).bufferedReader().use { it.readLines() }

private fun MemoryMappingTree.write(output: File) {
	output.parentFile.mkdirs()
	MappingWriter.create(output.toPath(), MappingFormat.TINY_2_FILE).use(::accept)
}

private fun fieldDescriptors(client: File): Map<String, String> =
	buildMap {
		ZipFile(client).use { zip ->
			zip.entries().asSequence().filter { it.name.endsWith(".class") }.forEach { entry ->
				val reader = ClassReader(zip.getInputStream(entry).use { it.readBytes() })
				val collector =
					object : ClassVisitor(Opcodes.ASM9) {
						override fun visitField(
							access: Int, name: String, descriptor: String, signature: String?, value: Any?,
						): FieldVisitor? {
							put("${reader.className}/$name", descriptor)
							return null
						}
					}
				reader.accept(collector, ClassReader.SKIP_CODE)
			}
		}
	}
