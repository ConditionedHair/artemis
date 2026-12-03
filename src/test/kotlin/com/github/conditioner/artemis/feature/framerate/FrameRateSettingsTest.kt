package com.github.conditioner.artemis.feature.framerate

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.retained.Container
import com.github.conditioner.artemis.ui.retained.TextField
import com.github.conditioner.artemis.ui.settings.control.IntegerSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.retainedView
import java.awt.Color
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FrameRateSettingsTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun retainedFormatFieldWritesSettingsImmediatelyIncludingEmptyFormat() {
        val hud = FrameRateHud()
        val row = TextSettingControl("Format", "format").retainedView(hud, 400.0) as Container
        val field = row.children.filterIsInstance<TextField>().single()
        assertEquals("#fps", field.value)
        field.onValueChange("#fps / #low1")
        assertEquals("#fps / #low1", hud.settings["format"])
        field.onValueChange("")
        assertEquals("", hud.settings["format"])
    }

    @Test
    fun integerFieldRejectsInvalidInputAndKeepsTheSettingAnInteger() {
        val hud = FrameRateHud()
        val row =
            IntegerSettingControl("Hide above", "hideabove", 0..100000).retainedView(hud, 400.0)
                as Container
        val field = row.children.filterIsInstance<TextField>().single()
        field.onValueChange("144")
        assertEquals(144, hud.settings.getInt("hideabove"))
        for (invalid in listOf("", "no", "1.5", "99999999999999")) field.onValueChange(invalid)
        assertEquals(144, hud.settings.getInt("hideabove"))
        field.onValueChange("-1")
        assertEquals(0, hud.settings.getInt("hideabove"))
        field.onValueChange("200000")
        assertEquals(100000, hud.settings.getInt("hideabove"))
    }

    @Test
    fun legacyConfigGainsNewDefaultsWithoutResettingAppearanceOrPosition() {
        val directory = temporary.newFolder().toPath()
        val position = ScreenPosition(12.0, 34.0, ScreenPosition.Anchor.TOP_LEFT)
        val old =
            ConfigurableMod(
                mapOf(
                    "enabled" to true,
                    "mode" to 1,
                    "smoothfps" to 1,
                    "position" to position,
                    "scale" to 1.7,
                    "fpscolor" to Color.PINK,
                ),
                emptyList(),
            )
        ModSettingsStore.saveSettings(directory, loaded(old))
        val hud = FrameRateHud()
        hud.settings = ModSettingsStore.loadSettings(directory, loaded(hud), hud.settings.asMap())
        assertEquals("#fps", hud.settings["format"])
        assertEquals(1.0, hud.settings.getDouble("updaterate"), 0.0)
        assertEquals(0, hud.settings.getInt("accuracy"))
        assertTrue(hud.settings.getBoolean("enabled"))
        assertEquals(1, hud.settings.getInt("mode"))
        assertEquals(1, hud.settings.getInt("smoothfps"))
        assertEquals(1.7, hud.settings.getDouble("scale"), 0.0)
        assertEquals(Color.PINK, hud.settings["fpscolor"])
        val restored = hud.settings.get("position", ScreenPosition::class.java)
        assertEquals(position.x, restored.x, 0.0)
        assertEquals(position.y, restored.y, 0.0)
        hud.settings["format"] = "#avg / #low01"
        hud.settings["hideabove"] = 240
        hud.settings["qualitymin"] = 20.0
        ModSettingsStore.saveSettings(directory, loaded(hud))
        val fresh = FrameRateHud()
        fresh.settings =
            ModSettingsStore.loadSettings(directory, loaded(fresh), fresh.settings.asMap())
        assertEquals("#avg / #low01", fresh.settings["format"])
        assertEquals(240, fresh.settings.getInt("hideabove"))
        assertEquals(20.0, fresh.settings.getDouble("qualitymin"), 0.0)
        assertEquals(Color.PINK, fresh.settings["fpscolor"])
    }

    @Test
    fun shippedHudConstructsUsingOnlyRelocatedKotlinDependencies() {
        val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
        URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
            val type =
                loader.loadClass("com.github.conditioner.artemis.feature.framerate.FrameRateHud")
            val hud = type.getConstructor().newInstance()
            val settings = type.getMethod("getSettings").invoke(hud)
            assertEquals(
                "#fps",
                settings.javaClass.getMethod("get", String::class.java).invoke(settings, "format"),
            )
        }
    }

    private fun loaded(instance: Mod) =
        object : LoadedMod<Mod> {
            override val mod = instance
            override val id = "FPSDisplay"
            override val displayName = "FPS"
            override val supportedVersions = arrayOf("1.8.9")
        }
}
