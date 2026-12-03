package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.game.DisplayAccess
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** HUD positioned in a 450 by 253.125 design space. */
abstract class HudMod(defaults: Map<String, Any?>, settingsSections: List<SettingsSection>) :
    ConfigurableMod(
        mapOf(
            "position" to ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT),
            "scale" to 1.0,
        ) + defaults,
        settingsSections,
    ) {
    /** True while the position editor requests representative preview content. */
    var showPreview = false

    open fun beginRender() {}

    abstract fun buildContent(group: ElementGroup)

    abstract val width: Double

    abstract val height: Double

    open val realWidth: Double
        get() = width * DisplayAccess.scaledWidth / 450.0

    open val realHeight: Double
        get() = height * DisplayAccess.scaledHeight / 253.125
}
