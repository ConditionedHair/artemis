package com.github.conditioner.artemis.mod.impl.waypoints

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.PositionSample
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal class WaypointRenderer(private val mod: WaypointsMod) {
	fun draw(renderer: GuiRenderer) {
		val platform = ArtemisClient.platform
		val position = platform.observations.position ?: return
		val shown = nearby(position).ifEmpty { return }
		val camera = platform.observations.camera ?: return
		val projection = WaypointProjection(camera, platform.scaledWidth, platform.scaledHeight)
		renderer.beginScreenLayer()
		for ((waypoint, _) in shown) {
			if (waypoint.beam && mod.beams.value) drawBeam(renderer, projection, waypoint)
		}
		for ((waypoint, distance) in shown) {
			if (waypoint.label) drawLabel(renderer, projection, waypoint, distance)
		}
	}

	private fun nearby(position: PositionSample): List<Pair<Waypoint, Double>> =
		mod.current()
			.filter { it.visible && it.dimension == position.dimension }
			.map { it to it.distanceFrom(position) }
			.filter { (_, distance) -> distance <= mod.range.value.blocks }
			.sortedByDescending { (_, distance) -> distance }

	private fun Waypoint.distanceFrom(position: PositionSample): Double {
		val dx = x - position.x
		val dy = y - position.y
		val dz = z - position.z
		return sqrt(dx * dx + dy * dy + dz * dz)
	}

	private fun drawBeam(renderer: GuiRenderer, projection: WaypointProjection, waypoint: Waypoint) {
		for ((radius, alpha) in BEAM_LAYERS) {
			projection.column(waypoint.x, waypoint.y, waypoint.y + BEAM_HEIGHT, waypoint.z, radius)
				?.let { renderer.drawTriangleStrip(it, waypoint.color.withAlpha(alpha)) }
		}
	}

	private fun drawLabel(renderer: GuiRenderer, projection: WaypointProjection, waypoint: Waypoint, distance: Double) {
		val point = projection.point(waypoint.x, waypoint.y + LABEL_HEIGHT, waypoint.z) ?: return
		val scale = mod.scale.value.coerceIn(0.5, 2.0)
		val padding = mod.padding.value.coerceIn(0.0, 10.0)
		val metres = if (mod.showDistance.value) "${distance.roundToInt()}m" else ""
		val nameWidth = renderer.stringWidth(waypoint.name)
		val metresWidth = if (metres.isEmpty()) 0.0 else renderer.stringWidth(metres) + SPACING
		val width = DOT + SPACING + nameWidth + metresWidth + padding * 2
		val height = renderer.fontHeight + padding * 2
		val radius = minOf(CORNER, height / 2)
		Canvas(renderer, point.x - width * scale / 2, point.y - height * scale / 2, scale).at(0.0, 0.0) {
			if (mod.background.value) rectangle(0.0, 0.0, width, height, mod.backgroundStyle.resolve(), radius)
			if (mod.border.value) roundedOutline(0.0, 0.0, width, height, radius, BORDER, waypoint.color)
			rectangle(padding, (height - DOT) / 2, DOT, DOT, waypoint.color, DOT / 2)
			val end = text(waypoint.name, padding + DOT + SPACING, padding, colorScheme.text)
			if (metres.isNotEmpty()) text(metres, end + SPACING, padding, colorScheme.muted)
		}
	}

	private companion object {
		const val BEAM_HEIGHT = 256.0
		const val LABEL_HEIGHT = 1.5
		const val DOT = 5.0
		const val SPACING = 4.0
		const val CORNER = 5.0
		const val BORDER = 0.75
		val BEAM_LAYERS = listOf(0.32 to 60, 0.14 to 120)
	}
}
