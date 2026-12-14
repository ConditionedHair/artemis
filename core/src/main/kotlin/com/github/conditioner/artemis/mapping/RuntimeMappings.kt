package com.github.conditioner.artemis.mapping

import java.io.InputStream

/**
 * Readable MCP symbols resolved against the bundled obfuscated-to-MCP SRG, without loading game
 * classes. Owners, names and descriptors supplied by callers are always readable, even when this
 * resolver produces obfuscated or explicitly configured runtime names.
 *
 * SRG has no hierarchy. Members must use their declaring readable owner unless SRG explicitly lists
 * them on the subclass too. We deliberately do not guess from unrelated classes with matching names.
 */
class RuntimeMappings private constructor(
	private val symbols: Symbols,
	private val obfuscate: Boolean,
	private val configured: Mappings? = null,
	private val readableFallback: Boolean = false,
) {
	operator fun get(readableClass: String): String {
		val owner = readableClass.asInternalName()
		val mapped = symbols.classes[owner]
		if (mapped != null) {
			return configured?.getClassMappingFromObf(mapped)?.classNameDeobf
				?: if (obfuscate && !readableFallback) mapped else owner
		}
		require(!owner.startsWith("net/minecraft/")) { "Unknown vanilla class: $owner" }
		return owner
	}

	/** Remaps every reference type, including arrays, arguments and return types. */
	fun descriptor(readableDescriptor: String): String =
		referenceType.replace(readableDescriptor) { match -> "L${get(match.groupValues[1])};" }

	fun method(owner: String, name: String, descriptor: String): String {
		val readableOwner = owner.asInternalName()
		get(readableOwner)
		// Validate descriptor classes in either namespace, not just when emitting obfuscated names.
		this.descriptor(descriptor)
		if (readableOwner !in symbols.classes || name == "<init>" || name == "<clinit>") return name
		val mapped = symbols.methods[Method(readableOwner, name, descriptor)]
		requireNotNull(mapped) { "Unknown vanilla method: $readableOwner/$name$descriptor" }
		configured?.getClassMappingFromObf(symbols.classes.getValue(readableOwner))?.let { ownerMapping ->
			val obfuscatedDescriptor = referenceType.replace(descriptor) { match ->
				"L${symbols.classes[match.groupValues[1]] ?: match.groupValues[1]};"
			}
			ownerMapping.getMethodMappingFromObf(mapped, obfuscatedDescriptor)?.let { return it.methodNameDeobf }
		}
		return if (obfuscate && (!readableFallback || configured?.getClassMappingFromObf(symbols.classes.getValue(readableOwner)) != null)) mapped else name
	}

	fun field(owner: String, name: String): String {
		val readableOwner = owner.asInternalName()
		get(readableOwner)
		if (readableOwner !in symbols.classes) return name
		val mapped = symbols.fields[Field(readableOwner, name)]
		requireNotNull(mapped) { "Unknown vanilla field: $readableOwner/$name" }
		return configured?.getClassMappingFromObf(symbols.classes.getValue(readableOwner))
			?.getFieldMappingFromObf(mapped)?.fieldNameDeobf
			?: if (obfuscate && (!readableFallback || configured?.getClassMappingFromObf(symbols.classes.getValue(readableOwner)) != null)) mapped else name
	}

	private data class Method(val owner: String, val name: String, val descriptor: String)

	private data class Field(val owner: String, val name: String)

	private data class Symbols(
		val classes: Map<String, String>,
		val obfuscatedOwners: Set<String>,
		val methods: Map<Method, String>,
		val fields: Map<Field, String>,
	)

	companion object {
		private const val RESOURCE = "/com/github/conditioner/artemis/mapping/obf-to-mcp.srg"
		private val referenceType = Regex("L([^;]+);")
		private val whitespace = Regex("\\s+")
		private val bundled by lazy {
			val stream = checkNotNull(RuntimeMappings::class.java.getResourceAsStream(RESOURCE)) {
				"Missing bundled runtime mappings: $RESOURCE"
			}
			stream.bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
		}

		val obfuscated: RuntimeMappings by lazy { RuntimeMappings(bundled, true) }
		val named: RuntimeMappings by lazy { RuntimeMappings(bundled, false) }

		/** Resolve readable symbols through the client's explicit obfuscated-to-runtime mapping. */
		fun configured(mappings: Mappings?): RuntimeMappings =
			if (mappings == null) obfuscated else RuntimeMappings(bundled, true, mappings)

		/** Unknown external owners (notably OptiFine's named classes) use readable symbols. */
		fun forClass(internalName: String): RuntimeMappings {
			val owner = internalName.asInternalName()
			if (owner in bundled.obfuscatedOwners) return obfuscated
			// Also rejects misspelled/unsupported vanilla owners instead of silently assuming MCP.
			named[owner]
			return named
		}

		/** Partial mappings can rename an owner without renaming its members. */
		fun matchesField(owner: String, name: String, actualName: String): Boolean =
			actualName == named.field(owner, name) || actualName == obfuscated.field(owner, name)

		fun matchesMethod(owner: String, name: String, descriptor: String, actualName: String): Boolean =
			actualName == named.method(owner, name, descriptor) ||
				actualName == obfuscated.method(owner, name, descriptor)

		/** Select member spelling from an observed field, independently of its owner's spelling. */
		fun forField(owner: String, name: String, actualName: String): RuntimeMappings = when (actualName) {
			obfuscated.field(owner, name) -> obfuscated
			named.field(owner, name) -> named
			else -> throw IllegalArgumentException("Unknown field spelling: $owner/$actualName (expected $name)")
		}

		/** The version adapter supplies its own SRG and optional runtime namespace. */
		fun forHooks(resource: String?, mappings: Mappings? = null): RuntimeMappings {
			val symbols = if (resource == null) bundled else {
				val stream = checkNotNull(RuntimeMappings::class.java.getResourceAsStream(resource)) {
					"Missing bundled runtime mappings: $resource"
				}
				stream.bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
			}
			return RuntimeMappings(symbols, true, mappings, readableFallback = mappings != null)
		}

		internal fun fromSrg(text: String, obfuscated: Boolean): RuntimeMappings =
			RuntimeMappings(parse(text), obfuscated)

		/** Takes ownership of the stream. */
		internal fun fromSrg(stream: InputStream, obfuscated: Boolean): RuntimeMappings =
			stream.bufferedReader(Charsets.UTF_8).use { fromSrg(it.readText(), obfuscated) }

		private fun parse(text: String): Symbols {
			val classes = linkedMapOf<String, String>()
			val methods = linkedMapOf<Method, String>()
			val fields = linkedMapOf<Field, String>()
			text.lineSequence().forEachIndexed { index, raw ->
				val line = raw.substringBefore('#').trim()
				if (line.isEmpty()) return@forEachIndexed
				val parts = line.split(whitespace)
				fun invalid(): Nothing =
					throw IllegalArgumentException("Invalid SRG at line ${index + 1}: $raw")
				fun member(path: String): Pair<String, String> {
					val slash = path.lastIndexOf('/')
					if (slash <= 0 || slash == path.lastIndex) invalid()
					return path.substring(0, slash) to path.substring(slash + 1)
				}
				when (parts[0]) {
					"PK:" -> if (parts.size != 3) invalid()
					"CL:" -> {
						if (parts.size != 3) invalid()
						classes[parts[2]] = parts[1]
					}
					"FD:" -> {
						if (parts.size != 3) invalid()
						val (owner, name) = member(parts[2])
						fields[Field(owner, name)] = member(parts[1]).second
					}
					"MD:" -> {
						if (parts.size != 5) invalid()
						val (owner, name) = member(parts[3])
						methods[Method(owner, name, parts[4])] = member(parts[1]).second
					}
					else -> invalid()
				}
			}
			return Symbols(classes, classes.values.toSet(), methods, fields)
		}
	}
}

/** Callers may pass readable dotted names or internal names; SRG keys are internal. */
private fun String.asInternalName(): String = replace('.', '/')
