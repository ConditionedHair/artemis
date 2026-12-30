package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.mod.ScreenPosition
import java.awt.Color

internal object SettingsFormat {
	private const val TYPE = "@type"
	private const val ID = "@id"
	private const val REFERENCE = "@ref"
	private const val VALUE = "value"
	private const val MAP = "HashMap"
	private const val INTEGER = "Integer"
	private val INTEGERS = setOf(INTEGER, "int", "java.lang.Integer")
	private const val COLOR = "java.awt.Color"
	private const val POSITION = "com.github.conditioner.artemis.mod.ScreenPosition"
	private val POSITIONS =
		setOf(
			POSITION,
			"com.github.conditoner.artemis.mod.ScreenPosition",
			"me.danterus.artemis.mod.ScreenPosition",
		)

	fun decode(json: String): Map<String, Any?> {
		val root = JsonParser(json).parse()
		require(root is Map<*, *>) { "Settings must contain a map" }
		val shared = HashMap<Any?, Any?>()
		return buildMap {
			for ((key, value) in root) {
				if (key != TYPE && key != ID) put(key as String, decodeValue(value, shared))
			}
		}
	}

	fun encode(settings: Map<String, Any?>): String = buildString {
		appendObject("", listOf(TYPE to MAP) + settings.toList())
	}

	private fun decodeValue(value: Any?, shared: MutableMap<Any?, Any?>): Any? {
		if (value !is Map<*, *>) return value
		value[REFERENCE]?.let { reference ->
			require(reference in shared) { "Unknown reference $reference" }
			return shared[reference]
		}
		val decoded =
			when (val type = value[TYPE]) {
				null -> value
				in INTEGERS -> Math.toIntExact(value.number(VALUE).toLong())
				COLOR -> Color(value.number(VALUE).toInt(), true)
				in POSITIONS -> decodePosition(value)
				else -> throw IllegalArgumentException("Unknown setting type $type")
			}
		value[ID]?.let { shared[it] = decoded }
		return decoded
	}

	private fun decodePosition(value: Map<*, *>): ScreenPosition {
		val anchor = value["anchor"]
		val name = if (anchor is Map<*, *>) anchor["name"] else anchor
		return ScreenPosition(
			value.coordinate("x"),
			value.coordinate("y"),
			name?.let { ScreenPosition.Anchor.valueOf(it.toString()) },
		)
	}

	private fun Map<*, *>.number(key: String): Number =
		requireNotNull(get(key) as? Number) { "Setting has no number named $key" }

	private fun Map<*, *>.coordinate(key: String): Double = (get(key) as? Number)?.toDouble() ?: 0.0

	private fun StringBuilder.appendValue(indent: String, value: Any?) {
		when (value) {
			null, is Boolean, is Long -> append(value)
			is String -> appendQuoted(value)
			is Int -> appendObject(indent, listOf(TYPE to INTEGER, VALUE to value.toLong()))
			is Double -> append(value.takeIf(Double::isFinite))
			is Color -> appendObject(indent, listOf(TYPE to COLOR, VALUE to value.rgb.toLong()))
			is ScreenPosition ->
				appendObject(
					indent,
					listOf(TYPE to POSITION, "x" to value.x, "y" to value.y, "anchor" to value.anchor?.name),
				)
			is Map<*, *> -> appendObject(indent, value.toList())
			is List<*> -> appendArray(indent, value)
			else -> throw IllegalArgumentException("Cannot store a ${value.javaClass.name}")
		}
	}

	private fun StringBuilder.appendObject(indent: String, entries: List<Pair<Any?, Any?>>) {
		val inner = "$indent  "
		entries.joinTo(this, ",\n", "{\n", "\n$indent}") { (key, value) ->
			buildString {
				append(inner)
				appendQuoted(key.toString())
				append(": ")
				appendValue(inner, value)
			}
		}
	}

	private fun StringBuilder.appendArray(indent: String, values: List<Any?>) {
		values.joinTo(this, ", ", "[", "]") { buildString { appendValue(indent, it) } }
	}

	private fun StringBuilder.appendQuoted(text: String) {
		append('"')
		for (character in text) {
			when (character) {
				'"', '\\' -> append('\\').append(character)
				'\n' -> append("\\n")
				'\r' -> append("\\r")
				'\t' -> append("\\t")
				in ' '..'~' -> append(character)
				else -> append("\\u").append(character.code.toString(16).padStart(4, '0'))
			}
		}
		append('"')
	}
}
