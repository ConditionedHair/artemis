package com.github.conditioner.artemis.ui.settings

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.screen.LegacySectionView
import com.github.conditioner.artemis.ui.screen.LegacySettingsView
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Honour an external legacy override unless that subclass explicitly supplies a retained view. */
private fun hasLegacyOverride(value: Any, vararg parameters: Class<*>): Boolean {
    val type = value.javaClass
    val retainedOwner =
        type
            .getMethod("createView", ConfigurableMod::class.java, Double::class.javaPrimitiveType)
            .declaringClass
    val legacyOwner = type.getMethod("buildContent", *parameters).declaringClass
    return retainedOwner != legacyOwner && retainedOwner.isAssignableFrom(legacyOwner)
}

fun SettingsContent.retainedView(mod: ConfigurableMod, width: Double): Element =
    if (
        hasLegacyOverride(
            this,
            ElementGroup::class.java,
            Double::class.javaPrimitiveType!!,
            ConfigurableMod::class.java,
            Boolean::class.javaPrimitiveType!!,
        )
    ) {
        LegacySettingsView(this, mod, width)
    } else createView(mod, width)

fun SettingsSection.retainedView(mod: ConfigurableMod, width: Double): Element =
    if (
        hasLegacyOverride(
            this,
            ElementGroup::class.java,
            Double::class.javaPrimitiveType!!,
            Double::class.javaPrimitiveType!!,
            ConfigurableMod::class.java,
            Boolean::class.javaPrimitiveType!!,
        )
    ) {
        LegacySectionView(this, mod, width)
    } else createView(mod, width)
