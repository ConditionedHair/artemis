package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.element.ElementGroup

/** Values correspond, in order, to named settings keys. */
abstract class SettingControl : SettingsContent {
    private val settings: Array<out String>
    private val versions: Array<GameVersion>
    protected var elementGroup: ElementGroup? = null

    constructor(
        text: String,
        height: Double,
        versions: Array<GameVersion>,
        vararg settings: String,
    ) : super(text, height) {
        this.versions = versions.clone()
        this.settings = settings.clone()
    }

    constructor(
        text: String,
        height: Double,
        vararg settings: String,
    ) : this(text, height, arrayOf(GameVersion.ONE_EIGHT_NINE), *settings)

    open val settingKeys: Array<String>
        get() = settings.map { it }.toTypedArray()

    open fun buildContent(group: ElementGroup) {
        elementGroup = group
    }

    open val supportedVersions: List<GameVersion>
        get() = versions.toList()

    abstract var values: Array<Any?>

    open fun mouseClicked(button: Int, mouseX: Double, mouseY: Double, panelOffsetY: Double) {}
}
