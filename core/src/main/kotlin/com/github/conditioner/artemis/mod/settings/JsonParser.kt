package com.github.conditioner.artemis.mod.settings

internal class JsonParser(private val text: String) {
	private var position = 0

	fun parse(): Any? {
		val value = readValue()
		skipWhitespace()
		if (position < text.length) fail("Unexpected text after the settings")
		return value
	}

	private fun readValue(): Any? =
		when (peek()) {
			'{' -> readObject()
			'[' -> readArray()
			'"' -> readString()
			else -> readLiteral()
		}

	private fun readObject(): Map<String, Any?> = buildMap {
		readEntries('{', '}') {
			if (peek() != '"') fail("Expected a quoted name")
			val name = readString()
			expect(':')
			put(name, readValue())
		}
	}

	private fun readArray(): List<Any?> = buildList { readEntries('[', ']') { add(readValue()) } }

	private inline fun readEntries(open: Char, close: Char, readEntry: () -> Unit) {
		expect(open)
		while (peek() != close) {
			readEntry()
			if (peek() != close) expect(',')
		}
		expect(close)
	}

	private fun readString(): String = buildString {
		expect('"')
		while (true) {
			when (val character = next()) {
				'"' -> return@buildString
				'\\' -> append(readEscape())
				else -> append(character)
			}
		}
	}

	private fun readEscape(): Char =
		when (val character = next()) {
			'"', '\\', '/' -> character
			'b' -> '\b'
			'f' -> '\u000c'
			'n' -> '\n'
			'r' -> '\r'
			't' -> '\t'
			'u' -> String(CharArray(4) { next() }).toIntOrNull(16)?.toChar() ?: fail("Invalid character code")
			else -> fail("Invalid escape \\$character")
		}

	private fun readLiteral(): Any? {
		val start = position
		while (position < text.length && text[position] !in DELIMITERS) position++
		return when (val literal = text.substring(start, position)) {
			"null" -> null
			"true" -> true
			"false" -> false
			"NaN" -> Double.NaN
			"Infinity" -> Double.POSITIVE_INFINITY
			"-Infinity" -> Double.NEGATIVE_INFINITY
			else -> literal.toLongOrNull() ?: literal.toDoubleOrNull() ?: fail("Unexpected value '$literal'")
		}
	}

	private fun peek(): Char {
		skipWhitespace()
		if (position == text.length) fail("Unexpected end of file")
		return text[position]
	}

	private fun next(): Char {
		if (position == text.length) fail("Unexpected end of file")
		return text[position++]
	}

	private fun expect(character: Char) {
		if (peek() != character) fail("Expected '$character'")
		position++
	}

	private fun skipWhitespace() {
		while (position < text.length && text[position].isWhitespace()) position++
	}

	private fun fail(message: String): Nothing =
		throw IllegalArgumentException("$message at character $position")

	private companion object {
		const val DELIMITERS = ",:]}[{\" \t\r\n"
	}
}
