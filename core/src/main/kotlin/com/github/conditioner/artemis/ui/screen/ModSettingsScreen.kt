package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.retainedView
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/**
 * Pushes declared settings into a legacy control's ordered values on first load, then writes the
 * control's values back. Only external declarations using the compatibility bridge need this.
 */
internal fun applySettingValues(
	mod: ConfigurableMod,
	controls: Iterable<SettingControl>,
	firstLoad: Boolean,
) {
	for (control in controls) {
		if (firstLoad) {
			control.values = control.settingKeys.map { mod.settings.values[it] }.toTypedArray()
		} else {
			val values = control.values
			control.settingKeys.forEachIndexed { index, key -> mod.settings.values[key] = values[index] }
		}
	}
}

/** Settings views are created once; built-in controls write settings directly on change. */
open class ModSettingsScreen(
	private val mod: ConfigurableMod,
	skipAnimation: Boolean,
	private val onBack: (() -> Unit)? = null,
) : MenuScreen(skipAnimation) {
	override val subtitle = "Module settings"
	override val closeLabel: String
		get() = if (onBack != null) "Back" else "Close"

	override fun closeMenu() {
		super.closeMenu()
		onBack?.invoke()
	}

	override fun keyTyped(
		key: KeyMapping?,
		character: Char,
		repeatEvent: Boolean,
	) {
		if (!scene.keyTyped(key, character, repeatEvent) && key == KeyMapping.KEY_ESCAPE)
			closeMenu()
	}

	private val sections =
		buildList {
			// Every HUD shares the lock toggle, so it is added here rather than per mod.
			if (mod is HudMod) add(SettingsGroup(8.0, BooleanSettingControl("Locked", mod.locked)))
			addAll(mod.settingsSections)
		}
	// Only legacy external sections use first-load array synchronisation.
	private var firstLoad = true

	override val title: String
		get() = mod.displayName

	override fun buildMenu() {
		val column =
			content.add(
				Column().apply {
					width = content.width
					gap = SEPARATION
				}
			)
		for (section in sections) {
			val view = section.retainedView(mod, content.width)
			if (view is LegacySectionView) {
				view.synchronise = { synchroniseControls(section) }
			}
			column.add(view)
		}
	}

	override fun afterRender() {
		firstLoad = false
	}

	/** The old ordered-value contract is isolated to external declarations using the bridge. */
	private fun synchroniseControls(section: SettingsSection) {
		if (section !is SettingsGroup) return
		applySettingValues(mod, section.controls.filterIsInstance<SettingControl>(), firstLoad)
	}

	override fun exit() {
		ModSettingsStore.save(mod)
	}

	companion object {
		const val SEPARATION = 10.0
	}
}
