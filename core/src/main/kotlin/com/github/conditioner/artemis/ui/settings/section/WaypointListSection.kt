package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.impl.waypoints.Waypoint
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointDimension
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointsMod
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.CursorExit
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WaypointScreen
import com.github.conditioner.artemis.ui.style.Border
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
				gap = Gap(3.0)
			}
			style { padding = Padding(2.0) }
			var shown: Pair<String?, Int>? = null
			on<Updated> {
				val current = ArtemisClient.platform.observations.worldId to mod.store.revision
				if (shown != current) {
					shown = current
					rebuild(this, width - 4.0)
				}
			}
		}

	private fun rebuild(view: Block, width: Double) {
		view.children.toList().forEach(view::removeChild)
		val waypoints = mod.current()
		if (waypoints.isEmpty()) view.child(emptyMessage(width))
		waypoints.forEach { view.child(row(view, it, width)) }
		view.child(
			Button("New waypoint").configure {
				bounds = BoundingBox(width = 100.0, height = 20.0)
				on<Clicked> { mod.draft()?.let { open(view, it, isNew = true) } }
			}
		)
	}

	private fun emptyMessage(width: Double) =
		Label("No waypoints here yet.").configure {
			bounds = BoundingBox(x = 4.0, width = width - 4.0, height = 14.0)
			style {
				fontSize = 0.8
				color = colorScheme.muted
			}
		}

	private fun row(view: Block, waypoint: Waypoint, width: Double) =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = width, height = ROW_HEIGHT)
			style {
				backgroundColor = colorScheme.surface
				border = Border(colorScheme.border)
				borderRadius = Theme.CARD_RADIUS
			}
			children(
				Block().configure {
					bounds = BoundingBox(8.0, 12.0, 8.0, 8.0)
					style {
						backgroundColor = waypoint.color
						borderRadius = 4.0
					}
				},
				Label(waypoint.name).configure {
					bounds = BoundingBox(24.0, 6.0, width - 24.0 - CONTROLS_WIDTH)
					style { fontSize = 0.9 }
				},
				Label(place(waypoint)).configure {
					bounds = BoundingBox(24.0, 19.0, width - 24.0 - CONTROLS_WIDTH)
					style {
						fontSize = 0.65
						color = colorScheme.muted
					}
				},
				Toggle(waypoint.visible).configure {
					bounds = BoundingBox(width - 132.0, 6.0, 26.0, 20.0)
					onChange { mod.store.replace(waypoint, waypoint.copy(visible = it)) }
				},
				Button("Edit").configure {
					bounds = BoundingBox(width - 100.0, 6.0, 40.0, 20.0)
					on<Clicked> { open(view, waypoint, isNew = false) }
				},
				deleteButton(waypoint).configure { bounds = BoundingBox(width - 56.0, 6.0, 50.0, 20.0) },
			)
		}

	private fun deleteButton(waypoint: Waypoint) =
		Button("Delete").configure {
			on<Clicked> { if (text == CONFIRM) mod.store.remove(waypoint) else text = CONFIRM }
			on<CursorExit> { text = "Delete" }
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
				host.arriveBy(MenuScreen.Entrance.POP)
				ScreenController.show(host)
			}
		)
	}

	private companion object {
		const val ROW_HEIGHT = 32.0
		const val CONTROLS_WIDTH = 138.0
		const val CONFIRM = "Sure?"
	}
}
