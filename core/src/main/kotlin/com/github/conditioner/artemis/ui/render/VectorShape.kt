package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.client.ArtemisClient
import java.awt.Color

class VectorShape(
	private val fill: List<Pair<Double, Double>>,
	private val edges: List<List<Pair<Double, Double>>>,
) {
	fun draw(renderer: GuiRenderer, x: Double, y: Double, scale: Double, color: Color) {
		fun placed(points: List<Pair<Double, Double>>) = points.map { (px, py) -> x + px * scale to y + py * scale }
		renderer.drawTriangleStrip(placed(fill), color)
		for (edge in edges) renderer.drawSmoothEdge(placed(edge), color)
	}

	companion object {
		fun fromTriangles(triangles: List<Pair<Double, Double>>, edges: List<List<Pair<Double, Double>>>) =
			VectorShape(
				triangles.chunked(3).flatMap { (a, b, c) -> listOf(a, a, b, c, c) },
				edges.map { it + it.first() },
			)
	}
}

fun GuiRenderer.drawSmoothEdge(points: List<Pair<Double, Double>>, color: Color, thickness: Double = 0.0) {
	val smoothing = 0.5 / ArtemisClient.platform.pixelsPerUnit
	for ((from, to) in points.zipWithNext()) {
		drawLine(from.first, from.second, to.first, to.second, maxOf(thickness, smoothing), color)
	}
}
