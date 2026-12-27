package com.github.conditioner.artemis.mod.impl.waypoints

import com.github.conditioner.artemis.mod.settings.Labeled
import java.awt.Color

data class Waypoint(
	val world: String,
	val name: String,
	val x: Double,
	val y: Double,
	val z: Double,
	val dimension: Int,
	val color: Color,
	val beam: Boolean = true,
	val label: Boolean = true,
	val visible: Boolean = true,
	val death: Boolean = false,
)

enum class WaypointDimension(val id: Int, override val label: String) : Labeled {
	OVERWORLD(0, "Overworld"),
	NETHER(-1, "Nether"),
	END(1, "The End");

	companion object {
		fun of(id: Int): WaypointDimension = entries.firstOrNull { it.id == id } ?: OVERWORLD
	}
}

enum class WaypointRange(override val label: String, val blocks: Double) : Labeled {
	NEAR("500 m", 500.0),
	MEDIUM("1000 m", 1000.0),
	FAR("5000 m", 5000.0),
	UNLIMITED("Unlimited", Double.POSITIVE_INFINITY),
}
