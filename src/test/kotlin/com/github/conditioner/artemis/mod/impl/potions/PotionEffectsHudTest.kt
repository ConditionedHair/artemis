package com.github.conditioner.artemis.mod.impl.potions

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.retained.Container
import com.github.conditioner.artemis.ui.retained.TextField
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.retainedView
import java.awt.Color
import java.io.File
import java.net.URLClassLoader
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PotionEffectsHudTest {
	@get:Rule val temporary = TemporaryFolder()

	private val effect = PotionEntry(1, "Speed", 2400, icon = 0)
	private val font =
		object : FontRenderer() {
			override val fontHeight = 9

			override fun getStringWidth(text: String) = text.replace(Regex("§."), "").length * 6

			override fun drawString(
				text: String,
				x: Double,
				y: Double,
				scaleX: Double,
				scaleY: Double,
				color: Color,
			) {}
		}

	@Test
	fun previewWorksBeforeBeginRenderAndClearsImmediatelyAfterEditorCloses() {
		var active = emptyList<PotionEntry>()
		var dummyCalls = 0
		val hud =
			PotionEffectsHud(
				{ active },
				{
					dummyCalls++
					listOf(effect, effect.copy(id = 5))
				},
				{ font },
			)
		assertEquals(0.0, hud.width, 0.0)
		assertEquals(0, dummyCalls)
		hud.showPreview = true
		assertTrue(hud.width > 0)
		assertEquals(40.0, hud.height, 0.0)
		active = listOf(effect)
		val previousCalls = dummyCalls
		assertEquals(19.0, hud.height, 0.0)
		assertEquals(previousCalls, dummyCalls)
		hud.settings["beneficial"] = 0
		assertEquals(0.0, hud.width, 0.0)
		assertEquals(previousCalls, dummyCalls)
		active = emptyList()
		hud.showPreview = false
		assertEquals(0.0, hud.height, 0.0)
		assertEquals(previousCalls, dummyCalls)
	}

	@Test
	fun controlsUpdateCoreOptionsAndPreserveExistingColorKeys() {
		val hud = PotionEffectsHud({ listOf(effect) }, { emptyList() }, { font })
		assertEquals(Color.WHITE, hud.settings["nameColor"])
		assertEquals(128, hud.settings.getInt("backgroundAlpha"))
		assertEquals(PotionLayout.Options(), hud.options())
		assertEquals(2.0, hud.settings.getDouble("spacing"), 0.0)
		assertEquals(3.0, hud.settings.getDouble("iconSpacing"), 0.0)
		assertEquals(63.0, hud.width, 0.0)
		assertEquals(19.0, hud.height, 0.0)
		val row =
			TextSettingControl("Custom Name", "customName").retainedView(hud, 400.0) as Container
		row.children.filterIsInstance<TextField>().single().onValueChange("[#effect]")
		hud.settings["amplifierStyle"] = 1
		hud.settings["nameBold"] = 1
		assertEquals("§l[Speed] 1", PotionLayout.name(effect, hud.options()))
		hud.settings["showIcon"] = 0
		hud.settings["showName"] = 0
		hud.settings["showDuration"] = 0
		assertEquals(0.0, hud.width, 0.0)
		assertEquals(0.0, hud.height, 0.0)
	}

	@Test
	fun oldSettingsGainCoreDefaultsWithoutLosingAppearanceOrPosition() {
		val directory = temporary.newFolder().toPath()
		val old =
			ConfigurableMod(
				mapOf(
					"enabled" to true,
					"nameColor" to Color.PINK,
					"backgroundAlpha" to 81,
					"scale" to 1.5,
					"position" to ScreenPosition(0.2, 0.3, ScreenPosition.Anchor.TOP_LEFT),
				),
				emptyList(),
			)
		ModSettingsStore.saveSettings(directory, loaded(old))
		val hud = PotionEffectsHud({ emptyList() }, { emptyList() }, { font })
		hud.settings = ModSettingsStore.loadSettings(directory, loaded(hud), hud.settings.asMap())
		assertEquals(Color.PINK, hud.settings["nameColor"])
		assertEquals(81, hud.settings.getInt("backgroundAlpha"))
		assertEquals(1.5, hud.settings.getDouble("scale"), 0.0)
		assertTrue(hud.settings.getBoolean("enabled"))
		assertEquals(0.2, hud.settings.get("position", ScreenPosition::class.java).x, 0.0)
		assertEquals(PotionLayout.Options(), hud.options())
		hud.settings["layout"] = 2
		hud.settings["customName"] = "[#effect]"
		hud.settings["nameBold"] = 1
		ModSettingsStore.saveSettings(directory, loaded(hud))
		val fresh = PotionEffectsHud({ emptyList() }, { emptyList() }, { font })
		fresh.settings =
			ModSettingsStore.loadSettings(directory, loaded(fresh), fresh.settings.asMap())
		assertEquals(hud.options(), fresh.options())
		assertEquals(Color.PINK, fresh.settings["nameColor"])
	}

	private fun loaded(instance: Mod) =
		object : LoadedMod<Mod> {
			override val mod = instance
			override val id = "PotionDisplay"
			override val displayName = "Potions"
			override val supportedVersions = arrayOf("1.8.9")
		}

	@Test
	fun shippedHudConstructsWithoutMinecraftOrUnrelocatedKotlin() {
		val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
		URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
			val type =
				loader.loadClass("com.github.conditioner.artemis.mod.impl.potions.PotionEffectsHud")
			val hud = type.getConstructor().newInstance()
			val settings = type.getMethod("getSettings").invoke(hud)
			assertEquals(
				"#effect",
				settings.javaClass
					.getMethod("get", String::class.java)
					.invoke(settings, "customName"),
			)
		}
	}
}
