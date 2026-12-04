package com.github.conditioner.artemis.mod.impl.clickrate

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import java.awt.Color
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ClickRateSettingsTest {
	@get:Rule val temporary = TemporaryFolder()

	@Test
	fun existingConfigRetainsTagModeAndAppearanceAndGainsNewOptions() {
		val directory = temporary.newFolder().toPath()
		val old = ConfigurableMod(mapOf("mode" to 1, "cpscolor" to Color.PINK, "scale" to 1.5), emptyList())
		ModSettingsStore.saveSettings(directory, loaded(old))
		val hud = ClickRateHud()
		hud.settings = ModSettingsStore.loadSettings(directory, loaded(hud), hud.settings.asMap())
		assertEquals(1, hud.settings.getInt("mode"))
		assertEquals(Color.PINK, hud.settings["cpscolor"])
		assertEquals(1.5, hud.settings.getDouble("scale"), 0.0)
		assertEquals(2, hud.settings.getInt("button"))
		assertEquals(" | ", hud.settings["divider"])
		assertEquals(0.0, hud.settings.getDouble("hideafter"), 0.0)
		hud.settings["button"] = 1
		hud.settings["divider"] = " / "
		hud.settings["hideafter"] = 5.0
		ModSettingsStore.saveSettings(directory, loaded(hud))
		val fresh = ClickRateHud()
		fresh.settings = ModSettingsStore.loadSettings(directory, loaded(fresh), fresh.settings.asMap())
		assertEquals(1, fresh.settings.getInt("button"))
		assertEquals(" / ", fresh.settings["divider"])
		assertEquals(5.0, fresh.settings.getDouble("hideafter"), 0.0)
		assertEquals(Color.PINK, fresh.settings["cpscolor"])
	}

	@Test
	fun shippedHudConstructsWithRelocatedDependencies() {
		val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
		URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
			val type = loader.loadClass("com.github.conditioner.artemis.mod.impl.clickrate.ClickRateHud")
			val hud = type.getConstructor().newInstance()
			val settings = type.getMethod("getSettings").invoke(hud)
			assertEquals(" | ", settings.javaClass.getMethod("get", String::class.java).invoke(settings, "divider"))
		}
	}

	private fun loaded(instance: Mod) = object : LoadedMod<Mod> {
		override val mod = instance
		override val id = "CPSDisplay"
		override val displayName = "CPS"
		override val supportedVersions = arrayOf("1.8.9")
	}
}
