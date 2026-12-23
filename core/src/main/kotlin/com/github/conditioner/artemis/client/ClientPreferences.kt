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

	val styledMenus: Setting<Boolean> = settings.boolean("styledMenus", true)

	val hudSnap: Setting<Boolean> = settings.boolean("hudSnap", true)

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

	fun setStyledMenus(styled: Boolean) {
		styledMenus.value = styled
		ModSettingsStore.save(this)
	}

	private fun apply() {
		Motion.reduced = reduceMotion.value
	}
}
