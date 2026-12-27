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
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WaypointScreen
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.KeySettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import com.github.conditioner.artemis.ui.settings.section.WaypointListSection
import java.awt.Color
import java.nio.file.Paths

class WaypointsMod : ConfigurableMod(), ModDescriptor by Companion {
	val createKey =
		settings.mapped(
			"createKey",
			KeyMapping.KEY_N,
			{ name: String -> KeyMapping.entries.firstOrNull { it.name == name } ?: KeyMapping.KEY_N },
			KeyMapping::name,
		)
	val deathWaypoint = settings.boolean("deathWaypoint", false)
	val beams = settings.boolean("beams", true)
	val range = settings.choice("range", WaypointRange.UNLIMITED)
	val showDistance = settings.boolean("showDistance", true)
	val scale = settings.double("scale", 1.0)
	val padding = settings.double("padding", 4.0)
	val border = settings.boolean("border", false)
	val background = settings.boolean("background", true)
	val backgroundStyle = settings.colorStyle("background", Color(0x0e0e12), alpha = 170)

	val store = WaypointStore(Paths.get("Artemis", "waypoints.txt"))

	private val renderer = WaypointRenderer(this)
	private var wasDead = false

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsHeading("This world"),
			WaypointListSection(this),
			SettingsHeading("Creating"),
			SettingsGroup(
				KeySettingControl("New Waypoint Key", createKey),
				BooleanSettingControl("Waypoint at Last Death", deathWaypoint),
			),
			SettingsHeading("Display"),
			SettingsGroup(
				BooleanSettingControl("Beams", beams),
				ChoiceSettingControl("Maximum Distance", range),
			),
			SettingsHeading("Label"),
			SettingsGroup(
				BooleanSettingControl("Show Distance", showDistance),
				SliderSettingControl("Scale", scale, 0.5, 2.0),
				SliderSettingControl("Padding", padding, 0.0, 10.0),
				BooleanSettingControl("Border", border),
				BooleanSettingControl("Background", background),
				ColorSettingControl("Background Color", backgroundStyle),
			),
		)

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
		renderer.draw(ScreenController.renderer)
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
