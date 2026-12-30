package com.github.conditioner.artemis.mod.impl.waypoints

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WaypointScreen
import com.github.conditioner.artemis.ui.settings.section.WaypointListSection
import java.awt.Color
import java.nio.file.Paths

class WaypointsMod : ConfigurableMod(), ModDescriptor by Companion {
	val store = WaypointStore(Paths.get("Artemis", "waypoints.txt"))

	init {
		settings.group("This world", WaypointListSection(this))
		settings.group("Creating")
	}

	val createKey = settings.key("createKey", KeyMapping.KEY_N, "New Waypoint Key")
	val deathWaypoint = settings.boolean("deathWaypoint", false, "Waypoint at Last Death")

	init {
		settings.group("Display")
	}

	val beams = settings.boolean("beams", true, "Beams")
	val range = settings.choice("range", WaypointRange.UNLIMITED, "Maximum Distance")

	init {
		settings.group("Label")
	}

	val showDistance = settings.boolean("showDistance", true, "Show Distance")
	val scale = settings.double("scale", 1.0, "Scale", 0.5..2.0)
	val padding = settings.double("padding", 3.5, "Padding", 0.0..10.0)
	val border = settings.boolean("border", false, "Border")
	val background = settings.boolean("background", true, "Background")
	val backgroundStyle = settings.colorStyle("background", HudElements.PLATE, "Background Color", alpha = HudElements.PLATE_ALPHA)

	init {
		settings.adoptLook { listOf(padding, border, background) }
	}

	private val renderer = WaypointRenderer(this)
	private var wasDead = false

	init {
		EventManager.register(this::onRender)
		EventManager.register(this::onKeyPress)
		EventManager.register(this::onTick)
	}

	fun current(): List<Waypoint> = ArtemisClient.platform.observations.worldId?.let(store::inWorld).orEmpty()

	fun draft(): Waypoint? {
		val observations = ArtemisClient.platform.observations
		val world = observations.worldId ?: return null
		val position = observations.position ?: return null
		return Waypoint(world, "", position.x, position.y, position.z, position.dimension, COLORS.first())
	}

	fun onRender(event: RenderGuiEvent) {
		val platform = ArtemisClient.platform
		if (!enabled.value || platform.currentScreen != null || platform.observations.hudHidden) return
		renderer.draw(ScreenController.renderer.hudRenderer)
	}

	fun onKeyPress(event: KeyPressEvent) {
		if (!enabled.value || event.isRepeatEvent || event.key != createKey.value) return
		if (ArtemisClient.platform.currentScreen != null || ScreenController.inputScreen != null) return
		draft()?.let { ScreenController.show(WaypointScreen(this, it, isNew = true)) }
	}

	fun onTick(event: TickEvent) {
		val dead = ArtemisClient.platform.observations.dead
		if (dead && !wasDead && enabled.value && deathWaypoint.value) {
			draft()?.let { store.replaceDeath(it.copy(name = "Last death", color = DEATH_COLOR, death = true)) }
		}
		wasDead = dead
	}

	companion object : ModDescriptor {
		override val id = "Waypoints"
		override val displayName = "Waypoints"
		override val description = "Mark places and find your way back to them."
		override val category = ModCategory.GAMEPLAY
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private val DEATH_COLOR = Color(0xff6b6b)

		val COLORS =
			listOf(
				Color(0xb9a8ff),
				Color(0x8fd3ff),
				Color(0x9ee6b8),
				Color(0xffd36b),
				Color(0xffa36b),
				Color(0xff6b6b),
				Color(0xff7ac6),
				Color(0xffffff),
			)
	}
}
