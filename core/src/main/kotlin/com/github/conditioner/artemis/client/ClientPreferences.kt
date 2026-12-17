package com.github.conditioner.artemis.client

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.motion.Motion

/**
 * Client-wide interface preferences, persisted like a mod's settings but never listed in
 * [com.github.conditioner.artemis.mod.ModRegistry]. Its `enabled` flag is unused.
 */
object ClientPreferences : ConfigurableMod() {
	override val displayName get() = "Interface"
	override val id get() = "Interface"
	override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")

	/** The game cannot read the OS preference: movement jumps to its target, colour fades stay. */
	val reduceMotion: Setting<Boolean> = settings.boolean("reduceMotion", false)

	/** HUD editor: snap to module edges and the screen centre. */
	val hudSnap: Setting<Boolean> = settings.boolean("hudSnap", true)

	/** HUD editor: show the placement grid and snap to it. */
	val hudGrid: Setting<Boolean> = settings.boolean("hudGrid", false)

	fun save() = ModSettingsStore.save(this)

	fun restore() {
		settings.values = ModSettingsStore.load(this)
		apply()
	}

	fun setReduceMotion(reduce: Boolean) {
		reduceMotion.value = reduce
		apply()
		ModSettingsStore.save(this)
	}

	private fun apply() {
		Motion.reduced = reduceMotion.value
	}
}
