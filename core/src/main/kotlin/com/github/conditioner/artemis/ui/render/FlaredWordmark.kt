package com.github.conditioner.artemis.ui.render

import java.awt.Color

object FlaredWordmark {
	const val WIDTH = 250.6

	private val letters =
		checkNotNull(javaClass.getResourceAsStream("/wordmark.txt"))
			.bufferedReader(Charsets.US_ASCII)
			.use { it.readText() }
			.trim()
			.split("\n\n")
			.map(::letter)

	val length = letters.size

	fun draw(renderer: GuiRenderer, centerX: Double, baseline: Double, scale: Double, color: (letter: Int) -> Color) {
		letters.forEachIndexed { index, shape -> shape.draw(renderer, centerX, baseline, scale, color(index)) }
	}

	private fun letter(definition: String): VectorShape {
		val (fills, edges) = definition.lines().partition { it.startsWith("fill ") }
		return VectorShape.fromTriangles(fills.flatMap(::points), edges.map(::points))
	}

	private fun points(line: String): List<Pair<Double, Double>> =
		line.substringAfter(' ').split(' ').map(String::toDouble).chunked(2) { (x, y) -> x to y }
}
