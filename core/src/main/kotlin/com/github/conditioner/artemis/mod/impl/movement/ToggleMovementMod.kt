package com.github.conditioner.artemis.mod.impl.movement

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.MovementPolicy
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

class ToggleMovementMod(private val clock: () -> Long = System::currentTimeMillis) :
	ConfigurableMod(), ModDescriptor by Companion {
	val toggleSprint = settings.booleanAsInt("toggleSprint", false)
	val toggleSneak = settings.booleanAsInt("toggleSneak", false)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				BooleanSettingControl("Toggle Sprint", toggleSprint),
				BooleanSettingControl("Toggle Sneak", toggleSneak),
			)
		)

	private var sprintPressTime = 0L
	var isSprintToggled = false
		private set

	private var sneakPressTime = 0L
	var isSneakToggled = false
		private set

	private val movement = object : MovementPolicy {
		override val sprint get() = enabled.value && isSprintToggled && toggleSprint.value
		override val sneak get() = enabled.value && isSneakToggled && toggleSneak.value
	}

	init {
		EventManager.register(this::onTick)
		EventManager.register(this::onKeyPress)
		EventManager.register(this::onKeyRelease)
		instance = this
	}

	fun onTick(event: TickEvent) {
		ArtemisClient.platform.input.updateMovement(movement)
	}

	fun onKeyPress(event: KeyPressEvent) {
		val key = event.key ?: return
		val input = ArtemisClient.platform.input
		if (key == input.binding(Keybind.SPRINT)) sprintPressTime = clock()
		if (key == input.binding(Keybind.SNEAK)) sneakPressTime = clock()
	}

	fun onKeyRelease(event: KeyReleaseEvent) {
		val key = event.key ?: return
		val input = ArtemisClient.platform.input
		if (key == input.binding(Keybind.SPRINT) && clock() - sprintPressTime < TAP_THRESHOLD_MILLIS)
			isSprintToggled = !isSprintToggled
		if (key == input.binding(Keybind.SNEAK) && clock() - sneakPressTime < TAP_THRESHOLD_MILLIS)
			isSneakToggled = !isSneakToggled
	}

	companion object : ModDescriptor {
		override val id = "ToggleSprintSneak"
		override val displayName = "ToggleSprint"
		override val description = "Sprint and sneak without holding keys."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private const val TAP_THRESHOLD_MILLIS = 500L

		var instance: ToggleMovementMod? = null
			private set
	}
}
