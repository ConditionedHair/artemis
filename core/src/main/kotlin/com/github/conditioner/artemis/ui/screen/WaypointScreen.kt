package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.impl.waypoints.Waypoint
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointCodec
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointDimension
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointsMod
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.callback.Submitted
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Choice
import com.github.conditioner.artemis.ui.component.impl.ColorField
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.component.impl.Swatches
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.settings.control.settingRow
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.opaque
import java.util.Locale

class WaypointScreen(
	private val mod: WaypointsMod,
	private val original: Waypoint,
	private val isNew: Boolean,
	private val onBack: (() -> Unit)? = null,
) : MenuScreen(onBack != null) {
	private var color = original.color
	private var saved = false

	private val name = TextField(original.name, "Name").configure { maxLength = NAME_LENGTH }
	private val x = coordinateField(original.x)
	private val y = coordinateField(original.y)
	private val z = coordinateField(original.z)
	private val dimension = Choice(WaypointDimension.entries, WaypointDimension.of(original.dimension)) { it.label }
	private val beam = Toggle(original.beam)
	private val label = Toggle(original.label)

	init {
		on<Opened> { input.focus(name) }
		listOf(name, x, y, z).forEach { field -> field.on<Submitted> { save() } }
	}

	override fun closeMenu() = animateClose { onBack?.invoke() }

	override fun content(): List<Component<*>> = header() + divider() + form()

	private fun header(): List<Component<*>> =
		listOf(
			Button(if (onBack != null) "Back" else "Cancel").configure {
				bounds = BoundingBox(14.0, 12.0, 58.0, 22.0)
				on<Clicked> { closeMenu() }
			},
			Label(if (isNew) "New waypoint" else "Edit waypoint").configure {
				bounds = BoundingBox(84.0, 16.0, 260.0)
				style { fontSize = 1.25 }
			},
			Button("Save").configure {
				bounds = BoundingBox(PANEL_WIDTH - 14.0 - 60.0, 12.0, 60.0, 22.0)
				primary()
				on<Clicked> { save() }
				on<Updated> { enabled = edited() != null }
			},
		)

	private fun divider() =
		Block().configure {
			bounds = BoundingBox(y = HEADER, width = PANEL_WIDTH, height = Theme.STROKE)
			style { backgroundColor = colorScheme.border }
		}

	private fun form() =
		Scroll().configure {
			bounds = BoundingBox(14.0, HEADER + 8.0, FORM_WIDTH, PANEL_HEIGHT - HEADER - 18.0)
			children(
				Block().configure {
					bounds.width = FORM_WIDTH
					layout {
						direction = Direction.VERTICAL
						gap = Gap(3.0)
					}
					children(
						settingRow("Name", FORM_WIDTH, name),
						settingRow("Dimension", FORM_WIDTH, dimension),
						settingRow("X", FORM_WIDTH, x),
						settingRow("Y", FORM_WIDTH, y),
						settingRow("Z", FORM_WIDTH, z),
						settingRow("Show Beam", FORM_WIDTH, beam),
						settingRow("Show Label", FORM_WIDTH, label),
						settingRow("Color", FORM_WIDTH, swatches()),
						customColor(),
					)
				}
			)
		}

	private fun swatches() =
		Swatches(WaypointsMod.COLORS, color).configure {
			bounds.width = Swatches.STEP * WaypointsMod.COLORS.size
			onChange { color = it }
			on<Updated> { value = color }
		}

	private fun customColor() =
		ColorField(color).configure {
			fillWidth = true
			onChange { color = it.opaque() }
			on<Updated> { value = color }
		}

	private fun coordinateField(value: Double) =
		TextField("%.2f".format(Locale.ROOT, value)).configure { maxLength = COORDINATE_LENGTH }

	private fun edited(): Waypoint? {
		return original.copy(
			name = name.value.trim().ifEmpty { return null },
			x = WaypointCodec.coordinate(x.value) ?: return null,
			y = WaypointCodec.coordinate(y.value) ?: return null,
			z = WaypointCodec.coordinate(z.value) ?: return null,
			dimension = dimension.value.id,
			color = color,
			beam = beam.checked,
			label = label.checked,
		)
	}

	private fun save() {
		if (saved) return
		val waypoint = edited() ?: return
		saved = true
		if (isNew) mod.store.add(waypoint) else mod.store.replace(original, waypoint)
		closeMenu()
	}

	private companion object {
		const val HEADER = 44.0
		const val FORM_WIDTH = PANEL_WIDTH - 28.0 - 6.0
		const val NAME_LENGTH = 40
		const val COORDINATE_LENGTH = 16
	}
}
