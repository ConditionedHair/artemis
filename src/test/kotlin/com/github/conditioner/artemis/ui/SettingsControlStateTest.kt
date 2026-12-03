package com.github.conditioner.artemis.ui

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import java.awt.Color
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsControlStateTest {
    @Test
    fun colorPickerExpandsInsideRowAndCollapsesOutsideIt() {
        val picker = ColorSettingControl("Colour", "color", "opacity", "chroma")
        picker.y = 20.0
        picker.mouseClicked(0, 0.0, 125.0, 100.0)
        assertEquals(60.0, picker.height, 0.0)
        picker.mouseClicked(0, 0.0, 190.0, 100.0)
        assertEquals(15.0, picker.height, 0.0)
    }

    @Test
    fun colorPickerRowBoundaryDoesNotExpand() {
        val picker = ColorSettingControl("Colour", "color", "opacity", "chroma")
        picker.y = 20.0
        picker.mouseClicked(0, 0.0, 120.0, 100.0)
        assertEquals(15.0, picker.height, 0.0)
    }

    @Test
    fun hiddenDependentControlPreservesSavedValues() {
        val wrapped = RecordingControl()
        val dependent = ConditionalSettingControl(wrapped, "show", true)
        dependent.buildContent(detachedGroup(), 100.0, moduleWithSettings(false), false)
        assertEquals(0.0, dependent.height, 0.0)
        assertEquals(0, wrapped.buildCount)
        assertArrayEquals(arrayOf<Any>("saved"), dependent.values)
    }

    @Test
    fun visibleDependentControlForwardsValuesAndCoordinates() {
        val wrapped = RecordingControl()
        val dependent = ConditionalSettingControl(wrapped, "show", true)
        dependent.buildContent(detachedGroup(), 100.0, moduleWithSettings(true), false)
        dependent.values = arrayOf("changed")
        dependent.y = 42.0
        assertEquals(15.0, dependent.height, 0.0)
        assertEquals(1, wrapped.buildCount)
        assertEquals(42.0, wrapped.y, 0.0)
        assertEquals(42.0, dependent.y, 0.0)
        assertArrayEquals(arrayOf<Any>("changed"), dependent.values)
    }

    // A detached tree satisfies the Kotlin drawing contract without native/game state.
    private fun detachedGroup() = ElementGroup("test", 0.0, 0.0, 1.0, 1.0, Color.WHITE)

    private fun moduleWithSettings(show: Boolean): ConfigurableMod =
        ConfigurableMod(hashMapOf<String, Any?>("show" to show, "value" to "saved"), emptyList())

    private class RecordingControl : SettingControl("Test", 15.0, "value") {
        var buildCount = 0
        override var values: Array<Any?> = arrayOf("initial")

        override fun buildContent(
            group: ElementGroup,
            width: Double,
            mod: ConfigurableMod,
            firstLoad: Boolean,
        ) {
            buildCount++
        }
    }
}
