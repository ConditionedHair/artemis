package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.settings.retainedView
import java.awt.Color

/** Vertical stack of version-supported controls. Integer layout rounding is intentional. */
open class SettingsGroup(padding: Double, vararg controls: SettingsContent) : SettingsSection() {
    open val controls: Array<SettingsContent> = arrayOf(*controls)
        get() = field.clone()

    private val retainedPadding = padding

    override fun createView(mod: ConfigurableMod, width: Double): Element =
        Column().apply {
            this.width = width
            this.padding = retainedPadding / 2.0
            gap = 3.0
            for (control in controls) {
                if (
                    control !is SettingControl || ArtemisClient.version in control.supportedVersions
                ) {
                    add(control.retainedView(mod, (width - this.padding * 2.0).coerceAtLeast(0.0)))
                }
            }
        }

    init {
        var contentHeight = 0
        for (control in controls) contentHeight = (contentHeight + control.height).toInt()
        height = contentHeight + padding
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        separation: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        var controlY = separation.toInt() / 2
        for (control in controls) {
            if (control !is SettingControl || ArtemisClient.version in control.supportedVersions) {
                val controlGroup =
                    ElementGroup(
                        "configGroup$controlY",
                        0.0,
                        controlY.toDouble(),
                        1.0,
                        1.0,
                        Color.WHITE,
                    )
                group.addChild(controlGroup)
                control.buildContent(controlGroup, width, mod, firstLoad)
                control.y = controlY.toDouble()
                controlY = (controlY + control.height).toInt()
            }
        }
        height = controlY.toDouble()
    }

    override var y: Double
        get() = super.y
        set(value) {
            for (control in controls) control.y += value
            super.y = value
        }
}
