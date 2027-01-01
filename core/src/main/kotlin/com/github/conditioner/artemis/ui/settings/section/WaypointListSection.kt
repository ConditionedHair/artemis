package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.impl.waypoints.Waypoint
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointDimension
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointsMod
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.ConfirmButton
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Entrance
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WaypointScreen
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import kotlin.math.floor

class WaypointListSection(private val mod: WaypointsMod) : SettingsSection {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			layout {
				direction = Direction.VERTICAL
			}
			var shown: Pair<String?, Int>? = null
			var known = emptySet<Waypoint>()
			on<Updated> {
				val current = ArtemisClient.platform.observations.worldId to mod.store.revision
				if (shown != current) {
					val sameWorld = shown?.first == current.first
					shown = current
					val waypoints = mod.current()
					rebuild(this, waypoints, width) { sameWorld && waypoints.size > known.size && it !in known }
					known = waypoints.toSet()
				}
			}
		}

	private fun rebuild(view: Block, waypoints: List<Waypoint>, width: Double, isNew: (Waypoint) -> Boolean) {
		view.children.toList().forEach(view::removeChild)
		if (waypoints.isEmpty()) view.child(emptyMessage(width))
		for (waypoint in waypoints) {
			val row = view.child(row(view, waypoint, width))
			if (isNew(waypoint)) Entrance(row).play()
		}
		view.child(newButton(view, width))
	}

	private fun newButton(view: Block, width: Double) =
		Block().configure {
			bounds.width = width
			style { padding = Padding(top = 10.0, bottom = 4.0) }
			children(Button("New waypoint").configure { on<Clicked> { mod.draft()?.let { open(view, it, isNew = true) } } })
		}

	private fun emptyMessage(width: Double) =
		Block().configure {
			bounds.width = width
			style { padding = Padding(top = 8.0) }
			children(Label("No waypoints here yet.").configure { style { fontSize = Theme.BODY_SIZE } })
		}

	private fun row(view: Block, waypoint: Waypoint, width: Double) =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = width, height = ROW_HEIGHT)
			val nameWidth = width - NAME_LEFT - CONTROLS_WIDTH
			children(
				Block().configure {
					bounds = BoundingBox(0.0, 8.0, 7.0, 7.0)
					style {
						backgroundColor = waypoint.color
						borderRadius = 3.5
					}
				},
				Label(waypoint.name).configure {
					bounds = BoundingBox(NAME_LEFT, 6.0, nameWidth)
					style { fontSize = Theme.BODY_SIZE }
				},
				Label(place(waypoint)).configure {
					bounds = BoundingBox(NAME_LEFT, 18.0, nameWidth)
					style {
						fontSize = Theme.SMALL_SIZE
						color = colorScheme.muted
					}
				},
				Button("Edit", ButtonLook.GHOST).configure {
					bounds = BoundingBox(width - 88.0, 7.0, 20.0)
					on<Clicked> { open(view, waypoint, isNew = false) }
				},
				ConfirmButton("Delete", "Sure?") { mod.store.remove(waypoint) }.configure { bounds = BoundingBox(width - 60.0, 7.0, 32.0) },
				Toggle(waypoint.visible).configure {
					bounds = BoundingBox(width - Toggle.TRACK_WIDTH, 8.5, Toggle.TRACK_WIDTH)
					onChange { mod.store.replace(waypoint, waypoint.copy(visible = it)) }
				},
				Block().configure {
					bounds = BoundingBox(y = ROW_HEIGHT - Theme.STROKE, width = width, height = Theme.STROKE)
					style { backgroundColor = colorScheme.line }
				},
			)
		}

	private fun place(waypoint: Waypoint): String {
		val position = listOf(waypoint.x, waypoint.y, waypoint.z).joinToString(", ") { floor(it).toInt().toString() }
		return "$position in ${WaypointDimension.of(waypoint.dimension).label}"
	}

	private fun open(view: Block, waypoint: Waypoint, isNew: Boolean) {
		val host = view.screen as? MenuScreen ?: return
		ScreenController.close(host)
		ScreenController.show(
			WaypointScreen(mod, waypoint, isNew) {
				host.returnTo()
				ScreenController.show(host)
			}
		)
	}

	private companion object {
		const val ROW_HEIGHT = 35.0
		const val NAME_LEFT = 13.0
		const val CONTROLS_WIDTH = 92.0
	}
}
