package com.github.conditioner.artemis.client

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.motion.Motion

object ClientPreferences : ConfigurableMod() {
	override val displayName = "Interface"
	override val id = "Interface"
	override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	val reduceMotion: Setting<Boolean> = settings.boolean("reduceMotion", false)

	val hudSnap: Setting<Boolean> = settings.boolean("hudSnap", true)

	val hudGrid: Setting<Boolean> = settings.boolean("hudGrid", false)

	val compactCatalog: Setting<Boolean> = settings.boolean("compactCatalog", false)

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

	fun setCompactCatalog(compact: Boolean) {
		compactCatalog.value = compact
		save()
	}

	private fun apply() {
		Motion.reduced = reduceMotion.value
	}
}
