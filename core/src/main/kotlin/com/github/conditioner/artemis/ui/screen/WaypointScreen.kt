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
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.Choice
import com.github.conditioner.artemis.ui.component.impl.ColorField
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.component.impl.Swatches
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.component.impl.Title
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.settings.control.settingRow
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.util.opaque
import java.util.Locale

class WaypointScreen(
	private val mod: WaypointsMod,
	private val original: Waypoint,
	private val isNew: Boolean,
	private val onBack: (() -> Unit)? = null,
) : MenuScreen(if (onBack == null) MenuArrival.OPEN else MenuArrival.FORWARD) {
	private var color = original.color
	private var saved = false

	private val name = TextField(original.name, "Name").configure { maxLength = NAME_LENGTH }
	private val x = coordinateField("X", original.x)
	private val y = coordinateField("Y", original.y)
	private val z = coordinateField("Z", original.z)
	private val dimension = Choice(WaypointDimension.entries, WaypointDimension.of(original.dimension)) { it.label }
	private val beam = Toggle(original.beam)
	private val label = Toggle(original.label)

	init {
		on<Opened> { input.focus(name) }
		listOf(name, x, y, z).forEach { field -> field.on<Submitted> { save() } }
	}

	override fun closeMenu() {
		val back = onBack ?: return animateClose {}
		ScreenController.close(this)
		back()
	}

	override fun content(): List<Component<*>> = header() + form()

	private fun header(): List<Component<*>> =
		listOf(
			stage.draw(horizontalLine(Theme.STROKE, HEADER_HEIGHT, PANEL_WIDTH - Theme.STROKE * 2), 60),
			stage.settle(Button(look = ButtonLook.GHOST, glyph = GlyphShape.BACK), 40).configure {
				bounds = BoundingBox(PANE_PADDING, 14.5, 16.0)
				on<Clicked> { closeMenu() }
			},
			stage.settle(Title(if (isNew) "New waypoint" else "Edit waypoint"), 60).configure { bounds = BoundingBox(46.0, 15.0, 260.0, 20.0) },
			stage.settle(Button("Save", ButtonLook.PRIMARY), 80).configure {
				bounds = BoundingBox(PANEL_WIDTH - PANE_PADDING - 42.0, 14.5, 42.0)
				on<Clicked> { save() }
				on<Updated> { enabled = edited() != null }
			},
		)

	private fun form() =
		Scroll().configure {
			bounds = BoundingBox(PANE_PADDING, HEADER_HEIGHT + 10.0, FORM_WIDTH, PANEL_HEIGHT - HEADER_HEIGHT - 11.0)
			children(
				Block().configure {
					bounds.width = FORM_WIDTH
					layout { direction = Direction.VERTICAL }
					children(
						field("Name", name),
						field("Position", position()),
						field("Dimension", dimension),
						field("Beam", beam),
						field("Label", label),
						field("Color", swatches()),
						customColor(),
					)
					children.forEachIndexed { index, row -> stage.settle(row, 100L + index * 24) }
				}
			)
		}

	private fun field(title: String, control: Component<*>): Component<*> {
		if (control is TextField || control is Choice<*>) control.bounds.width = CONTROL_WIDTH
		return settingRow(title, FORM_WIDTH, control)
	}

	private fun position() =
		Block().configure {
			bounds.width = CONTROL_WIDTH
			layout { gap = Gap(COORDINATE_GAP) }
			children(listOf(x, y, z).onEach { it.bounds.width = (CONTROL_WIDTH - COORDINATE_GAP * 2) / 3 })
		}

	private fun swatches() =
		Swatches(WaypointsMod.COLORS, color).configure {
			bounds.width = Swatches.STEP * WaypointsMod.COLORS.size
			onChange { color = it }
			on<Updated> { value = color }
		}

	private fun customColor() =
		Block().configure {
			bounds.width = FORM_WIDTH
			style { padding = Padding(top = 8.0, bottom = 8.0) }
			children(
				ColorField(color).configure {
					fillWidth = true
					onChange { color = it.opaque() }
					on<Updated> { value = color }
				}
			)
		}

	private fun coordinateField(axis: String, value: Double) =
		TextField("%.2f".format(Locale.ROOT, value), prefix = axis).configure { maxLength = COORDINATE_LENGTH }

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
		const val FORM_WIDTH = 348.0
		const val CONTROL_WIDTH = 190.0
		const val COORDINATE_GAP = 10.0
		const val NAME_LENGTH = 40
		const val COORDINATE_LENGTH = 16
	}
}
