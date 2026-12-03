package com.github.conditioner.artemis.ui

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** Exercises settings binding independently of the native renderer and game singleton. */
class SettingsScreenBindingTest {
    @Test
    fun firstLoadSuppliesValuesInDeclaredKeyOrder() {
        val control = SnapshotControl()
        val section = SettingsGroup(0.0, control)
        val mod = module(section)
        val screen = ModSettingsScreen(mod, true)
        synchronise(screen, section)
        assertArrayEquals(arrayOf<Any>("left saved", "right saved"), control.assignedValues)
        assertEquals(0, control.readCount)
    }

    @Test
    fun savingReadsOneConsistentSnapshotForAllBoundKeys() {
        val control = SnapshotControl()
        val section = SettingsGroup(0.0, control)
        val mod = module(section)
        val screen = ModSettingsScreen(mod, true)
        val firstLoad = ModSettingsScreen::class.java.getDeclaredField("firstLoad")
        firstLoad.isAccessible = true
        firstLoad.setBoolean(screen, false)
        synchronise(screen, section)
        assertEquals(1, control.readCount)
        assertEquals("left 1", mod.settings.get("left"))
        assertEquals("right 1", mod.settings.get("right"))
    }

    private fun module(section: SettingsSection): ConfigurableMod =
        ConfigurableMod(
            hashMapOf<String, Any?>("left" to "left saved", "right" to "right saved"),
            listOf(section),
        )

    private fun synchronise(screen: ModSettingsScreen, section: SettingsSection) {
        val synchronise =
            ModSettingsScreen::class
                .java
                .getDeclaredMethod("synchroniseControls", SettingsSection::class.java)
        synchronise.isAccessible = true
        synchronise.invoke(screen, section)
    }

    private class SnapshotControl : SettingControl("Pair", 15.0, "left", "right") {
        var assignedValues: Array<Any?>? = null
            private set

        var readCount = 0

        override fun buildContent(
            group: ElementGroup,
            width: Double,
            mod: ConfigurableMod,
            firstLoad: Boolean,
        ) {}

        override var values: Array<Any?>
            get() {
                readCount++
                return arrayOf("left $readCount", "right $readCount")
            }
            set(value) {
                assignedValues = value
            }
    }
}
