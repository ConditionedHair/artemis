package com.github.conditioner.artemis.mapping

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.util.Scanner
import java.util.regex.Pattern

/** Reader for Artemis's class headers and indented member mappings (not SRG or ProGuard). */
open class Mappings {
	private val byObfuscated = linkedMapOf<String, ClassMapping>()
	private val byDeobfuscated = linkedMapOf<String, ClassMapping>()

	@Throws(FileNotFoundException::class) constructor(file: File) : this(Scanner(file, "UTF-8"))

	@Throws(IOException::class) constructor(url: URL) : this(url.openStream())

	constructor(stream: InputStream) : this(Scanner(stream, "UTF-8"))

	/** Takes ownership of the scanner, including its underlying stream. */
	constructor(scanner: Scanner) {
		val parents = linkedMapOf<ClassMapping, List<String>>()
		var current: ClassMapping? = null
		var lineNumber = 0
		scanner.use { input ->
			while (input.hasNextLine()) {
				val line = input.nextLine().trim()
				lineNumber++
				if (line.isEmpty() || line.startsWith('#')) continue
				val colon = line.indexOf(':')
				if (colon >= 0) {
					val obfuscated = line.substring(0, colon).trim()
					// Java's semicolon split discards trailing empty tokens.
					val names = semicolon.split(line.substring(colon + 1).trim())
					if (obfuscated.isEmpty() || names[0].isEmpty()) throw invalid(lineNumber, line)
					val mapping = ClassMapping(names[0], mutableListOf(), mutableListOf())
					current = mapping
					byObfuscated[obfuscated] = mapping
					byDeobfuscated[names[0]] = mapping
					parents[mapping] = names.toList()
				} else {
					val parts = line.split(whitespace)
					val owner = current
					if (owner == null || parts.size != 3) throw invalid(lineNumber, line)
					val descriptorAt = parts[0].indexOf('(')
					if (descriptorAt < 0) {
						owner.fieldMappings.add(FieldMapping(parts[0], parts[2]))
					} else {
						owner.methodMappings.add(
							MethodMapping(
								parts[0].substring(0, descriptorAt),
								parts[0].substring(descriptorAt),
								parts[2].substringBefore('('),
							)
						)
					}
				}
			}
		}
		parents.forEach { (mapping, names) ->
			names.drop(1).forEach { getClassMappingFromObf(it)?.let(mapping::addSuperClass) }
		}
	}

	open fun getClassMappingFromObf(name: String): ClassMapping? = byObfuscated[name]

	open fun getClassMappingFromDeobf(name: String): ClassMapping? = byDeobfuscated[name]

	companion object {
		private val semicolon = Pattern.compile(";")
		private val whitespace = Regex("\\s+")

		private fun invalid(number: Int, line: String): IllegalArgumentException =
			IllegalArgumentException("Invalid mapping at line $number: $line")
	}
}
