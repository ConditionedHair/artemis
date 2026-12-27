package com.github.conditioner.artemis.mod.impl.waypoints

import java.awt.Color
import java.net.URLDecoder
import java.net.URLEncoder

internal object WaypointCodec {
	private const val FIELDS = 11
	private const val ENCODING = "UTF-8"

	fun encode(waypoint: Waypoint): String =
		with(waypoint) {
			listOf(escape(world), escape(name), x, y, z, dimension, color.rgb, beam, label, visible, death).joinToString("\t")
		}

	fun decode(line: String): Waypoint? {
		val fields = line.split('\t')
		if (fields.size != FIELDS) return null
		return try {
			Waypoint(
				world = unescape(fields[0]),
				name = unescape(fields[1]),
				x = coordinate(fields[2]) ?: return null,
				y = coordinate(fields[3]) ?: return null,
				z = coordinate(fields[4]) ?: return null,
				dimension = fields[5].toInt(),
				color = Color(fields[6].toInt()),
				beam = fields[7].toBooleanStrict(),
				label = fields[8].toBooleanStrict(),
				visible = fields[9].toBooleanStrict(),
				death = fields[10].toBooleanStrict(),
			)
		} catch (_: IllegalArgumentException) {
			null
		}
	}

	fun coordinate(text: String): Double? =
		text.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it in -LIMIT..LIMIT }

	private fun escape(text: String) = URLEncoder.encode(text, ENCODING)

	private fun unescape(text: String) = URLDecoder.decode(text, ENCODING)

	private const val LIMIT = 30_000_000.0
}
