package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.screen.LegacySettingsView

/** A row or expandable control inside a settings section. */
abstract class SettingsContent(open val text: String, var height: Double) {
    open var y: Double = 0.0

    /** Override to provide a retained view; the default adapts legacy extensions. */
    open fun createView(mod: ConfigurableMod, width: Double): Element =
        LegacySettingsView(this, mod, width)

    abstract fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    )
}
