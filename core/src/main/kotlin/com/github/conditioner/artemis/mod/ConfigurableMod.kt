package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.mod.settings.Settings

abstract class ConfigurableMod : Mod() {
	val settings = Settings { id }

	val enabled: Setting<Boolean> = settings.boolean("enabled", false)

	protected open val keptOnReset: Set<Setting<*>>
		get() = setOf(enabled)

	fun resetOptions() = settings.reset(keptOnReset)
}
