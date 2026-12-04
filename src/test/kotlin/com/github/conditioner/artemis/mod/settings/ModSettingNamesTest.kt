package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.impl.armor.ArmorHud
import com.github.conditioner.artemis.mod.impl.borderless.BorderlessWindowMod
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.mod.impl.clickrate.ClickRateHud
import com.github.conditioner.artemis.mod.impl.coordinates.CoordinatesHud
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.framerate.FrameRateHud
import com.github.conditioner.artemis.mod.impl.inventory.InventoryHud
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesHud
import com.github.conditioner.artemis.mod.impl.latency.LatencyHud
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseStrokesHud
import com.github.conditioner.artemis.mod.impl.movement.ToggleMovementMod
import com.github.conditioner.artemis.mod.impl.potions.PotionEffectsHud
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import java.awt.Color
import java.nio.charset.Charset
import java.nio.file.Files
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModSettingNamesTest {
	@get:Rule val temporary = TemporaryFolder()

	@Test fun everyBuiltInControlUsesDeclaredCanonicalSettingNames() = withMods { mods ->
		for (mod in mods) {
			val defaults = mod.settings.asMap()
			assertEquals(mod.javaClass.name, defaults.size, defaults.keys.map { it.lowercase(Locale.ROOT) }.distinct().size)
			for (key in defaults.keys) assertTrue(key, key.matches(Regex("[a-z][a-zA-Z0-9]*")))
			for (section in mod.settingsSections.filterIsInstance<SettingsGroup>()) {
				for (control in section.controls.filterIsInstance<SettingControl>()) {
					for (key in control.settingKeys) assertTrue("${mod.javaClass.simpleName}: $key", key in defaults)
				}
			}
		}
	}

	@Test fun everyBuiltInMigratesLegacyValuesAndSavesOnlyCanonicalKeys() = withMods { mods ->
		for (mod in mods) {
			val directory = temporary.newFolder().toPath()
			val defaults = mod.settings.asMap()
			val expected = defaults.mapValues { (_, value) ->
				when (value) {
					is Boolean -> !value
					is Int -> value + 1
					is Double -> value + 0.25
					is Color -> Color(12, 34, 56, 78)
					is String -> "$value-saved"
					else -> value
				}
			}
			val legacy = expected.mapKeys { (key, _) ->
				if (mod is KeystrokesHud && key in listOf("movement", "spacebar", "mouse", "sprint", "sneak"))
					key.uppercase(Locale.ROOT)
				else key.lowercase(Locale.ROOT)
			}
			val source = ConfigurableMod(legacy, emptyList())
			val entry = entry(source)
			ModSettingsStore.saveSettings(directory, entry)
			val restored = ModSettingsStore.loadSettings(directory, entry, defaults)
			assertEquals("${mod.javaClass.simpleName} keys", defaults.keys, restored.asMap().keys)
			for ((key, value) in expected) assertValue("${mod.javaClass.simpleName}: $key", value, restored[key])
			source.settings = restored
			ModSettingsStore.saveSettings(directory, entry)
			val json = String(Files.readAllBytes(directory.resolve("Example.config")), Charset.defaultCharset())
			for (key in defaults.keys.filter { it.any(Char::isUpperCase) }) {
				assertTrue(key, json.contains("\"$key\""))
				assertFalse(key, json.contains("\"${key.lowercase(Locale.ROOT)}\""))
			}
			val reloaded = ModSettingsStore.loadSettings(directory, entry, defaults)
			for ((key, value) in expected) assertValue("${mod.javaClass.simpleName}: $key", value, reloaded[key])
		}
	}

	private fun assertValue(message: String, expected: Any?, actual: Any?) {
		if (expected is ScreenPosition) {
			assertTrue(message, actual is ScreenPosition)
			actual as ScreenPosition
			assertEquals(message, expected.x, actual.x, 0.0)
			assertEquals(message, expected.y, actual.y, 0.0)
			assertEquals(message, expected.anchor, actual.anchor)
		} else assertEquals(message, expected, actual)
	}

	private fun entry(source: ConfigurableMod) = object : LoadedMod<ConfigurableMod> {
		override val mod = source
		override val id = "Example"
		override val displayName = "Example"
		override val supportedVersions = arrayOf("1.8.9")
	}

	private fun withMods(test: (List<ConfigurableMod>) -> Unit) {
		val mods = listOf(
			ArmorHud(), ClickRateHud(), FieldOfViewMod(), FrameRateHud(), CoordinatesHud(),
			ItemPhysicsMod(), InventoryHud(), KeystrokesHud(), MouseStrokesHud(), LegacyAnimationsMod(),
			ChatOptimizationsMod(), LatencyHud(), PotionEffectsHud(), ReachDistanceHud(),
			ToggleMovementMod(), BorderlessWindowMod(),
		).filterIsInstance<ConfigurableMod>()
		try {
			test(mods)
		} finally {
			mods.forEach(EventManager::unregister)
		}
	}
}
