package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

/** Compatibility only: external declarations can migrate to createView at their own pace. */
open class LegacySettingsView
private constructor(
    private val mod: ConfigurableMod,
    private val contentWidth: Double,
    private val contentHeight: () -> Double,
    private val build: (ElementGroup, Boolean) -> Unit,
    private val controls: List<SettingControl>,
    private val clicked: (Int, Double, Double, Double) -> Unit,
) : Element() {
    constructor(
        content: SettingsContent,
        mod: ConfigurableMod,
        width: Double,
    ) : this(
        mod,
        width,
        { content.height },
        { group, first -> content.buildContent(group, width, mod, first) },
        listOfNotNull(content as? SettingControl),
        { button, x, y, offset ->
            content.let { if (it is SettingControl) it.mouseClicked(button, x, y, offset) }
        },
    )

    protected constructor(
        section: SettingsSection,
        mod: ConfigurableMod,
        width: Double,
    ) : this(
        mod,
        width,
        { section.height },
        { group, first -> section.buildContent(group, width, 8.0, mod, first) },
        (section as? SettingsGroup)?.controls?.filterIsInstance<SettingControl>().orEmpty(),
        { button, x, y, offset ->
            (section as? SettingsGroup)?.controls?.filterIsInstance<SettingControl>()?.forEach {
                it.mouseClicked(button, x, y, offset)
            }
        },
    )

    private val legacy =
        object : Screen(true) {
            override fun renderScreen() {
                render()
            }
        }
    private lateinit var group: ElementGroup
    private var firstLoad = true
    var synchronise: (() -> Unit)? = null

    init {
        focusable = true
        onUpdate = {
            legacy.preRender()
            group = ElementGroup("compatibility", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
            build(group, firstLoad)
            legacy.addChild(group)
            val synchronise = synchronise
            if (synchronise != null) synchronise()
            else
                for (control in controls) {
                    if (firstLoad) {
                        control.values = control.settingKeys.map { mod.settings[it] }.toTypedArray()
                    } else {
                        val values = control.values
                        control.settingKeys.forEachIndexed { index, key ->
                            mod.settings[key] = values[index]
                        }
                    }
                }
            firstLoad = false
        }
    }

    override fun intrinsicSize(renderer: GuiRenderer) = contentWidth to contentHeight()

    override fun draw(renderer: GuiRenderer) {
        group.localX = left
        group.localY = top
        group.localScaleX = worldScaleX
        group.localScaleY = worldScaleY
        legacy.renderScreen()
    }

    override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
        if (button != 0) return false
        clicked(button, x, y, top)
        legacy.mouseClicked(button, x, y)
        return true
    }

    override fun pointerDrag(x: Double, y: Double) {
        legacy.mouseDragged(0, x, y)
    }

    override fun pointerUp(button: Int, x: Double, y: Double) {
        legacy.mouseReleased(button, x, y)
    }

    override fun focusChanged(focused: Boolean) {
        if (!focused && ::group.isInitialized) {
            legacy.mouseClicked(0, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY)
        }
    }

    override fun cancelInput() {
        focusChanged(false)
    }

    override fun keyTyped(key: InputCodes.KeyMapping?, char: Char, repeat: Boolean): Boolean {
        if (key == InputCodes.KeyMapping.KEY_ESCAPE || key == InputCodes.KeyMapping.KEY_TAB)
            return false
        legacy.keyTyped(key, char, repeat)
        return true
    }
}

class LegacySectionView(section: SettingsSection, mod: ConfigurableMod, width: Double) :
    LegacySettingsView(section, mod, width)
