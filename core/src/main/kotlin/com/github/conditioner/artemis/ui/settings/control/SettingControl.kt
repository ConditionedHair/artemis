package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.element.ElementGroup

/**
 * A settings row bound to declared settings. [settingKeys] and [values] are only the legacy
 * ordered-array bridge for declarations that build with `buildContent`.
 */
abstract class SettingControl : SettingsContent {
	private val settings: Array<String>
	private val versions: Array<GameVersion>
	protected var elementGroup: ElementGroup? = null

	constructor(
		text: String,
		height: Double,
		versions: Array<GameVersion>,
		vararg settings: String,
	) : super(text, height) {
		this.versions = versions.clone()
		this.settings = arrayOf(*settings)
	}

	/** Legacy declarations that address settings by key. Prefer the typed constructor. */
	constructor(
		text: String,
		height: Double,
		vararg settings: String,
	) : this(text, height, GameVersion.entries.filter { it != GameVersion.UNKNOWN }.toTypedArray(), *settings)

	constructor(
		text: String,
		height: Double,
		vararg settings: Setting<*>,
	) : this(text, height, *settings.map { it.key }.toTypedArray())

	open val settingKeys: Array<String>
		get() = settings.copyOf()

	open fun buildContent(group: ElementGroup) {
		elementGroup = group
	}

	open val supportedVersions: List<GameVersion>
		get() = versions.toList()

	abstract var values: Array<Any?>

	open fun mouseClicked(button: Int, mouseX: Double, mouseY: Double, panelOffsetY: Double) {}
}
