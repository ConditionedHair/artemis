package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.screen.LegacySectionView

/** One vertically laid-out section of a module settings panel. */
abstract class SettingsSection(height: Double = 0.0) {
    open var height: Double = height
        protected set

    open var y: Double = 0.0

    /** Override to provide a retained section; the default adapts legacy extensions. */
    open fun createView(mod: ConfigurableMod, width: Double): Element =
        LegacySectionView(this, mod, width)

    abstract fun buildContent(
        group: ElementGroup,
        width: Double,
        separation: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    )
}
