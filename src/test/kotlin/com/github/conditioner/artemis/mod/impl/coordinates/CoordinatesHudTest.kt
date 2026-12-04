package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import java.nio.file.Files
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.withDisplay
import java.awt.Color
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class CoordinatesHudTest {
	@get:Rule val temporary = TemporaryFolder()

	@Test fun renamedGpsProfilesRetainPlacementAndStylesAndGainNewDefaults() = withHud { hud ->
		val position = ScreenPosition(0.25, 0.5, ScreenPosition.Anchor.BOTTOM_RIGHT)
		val saved = ConfigurableMod(mapOf(
			"position" to position, "scale" to 1.5, "enabled" to true,
			"tagcolor" to Color.ORANGE, "gpsalpha" to 123, "backgroundradius" to 7.0,
		), emptyList())
		fun entry(mod: ConfigurableMod, id: String = hud.id) = object : LoadedMod<ConfigurableMod> {
			override val mod = mod
			override val id = id
			override val displayName = hud.displayName
			override val supportedVersions = arrayOf("1.8.9")
		}
		val directory = temporary.root.toPath()
		ModSettingsStore.saveSettings(directory, entry(saved, "GPSDisplay"))
		// The new ID intentionally has no automatic alias; rename the old profile explicitly.
		Files.move(directory.resolve("GPSDisplay.config"), directory.resolve("Coordinates.config"))
		hud.settings = ModSettingsStore.loadSettings(directory, entry(hud), hud.settings.asMap())
		val restored = hud.settings.get("position", ScreenPosition::class.java)
		assertEquals(position.x, restored.x, 0.0)
		assertEquals(position.y, restored.y, 0.0)
		assertEquals(position.anchor, restored.anchor)
		assertEquals(1.5, hud.settings.getDouble("scale"), 0.0)
		assertTrue(hud.settings.getBoolean("enabled"))
		assertEquals(Color.ORANGE, hud.settings["tagColor"])
		assertEquals(123, hud.settings.getInt("gpsAlpha"))
		assertEquals(7.0, hud.settings.getDouble("backgroundRadius"), 0.0)
		assertEquals(2, hud.settings.getInt("dimensionMode"))
		assertTrue(hud.settings.getBoolean("showX"))
		assertFalse(hud.settings.getBoolean("showYaw"))
		ModSettingsStore.saveSettings(directory, entry(hud))
		assertTrue(Files.exists(directory.resolve("Coordinates.config")))
		assertFalse(Files.exists(directory.resolve("GPSDisplay.config")))
	}

	@Test fun previewIsSeparateFromLiveSampleAndUnavailablePlayerClearsStalePosition() = withHud { hud ->
		CoordinatesHud::class.java.getDeclaredField("sample").apply { isAccessible = true }.set(hud, PositionSample(42.0, 80.0, -10.0))
		fun firstRow() = content(hud).updateAllChildren().filterIsInstance<MultiTextElement>().first().text
		assertEquals("X: 42", firstRow())
		hud.showPreview = true
		assertEquals("X: 129", firstRow())
		hud.showPreview = false
		assertEquals("X: 42", firstRow())
		// The fake platform has no supported game/player. Sampling must not load Minecraft.
		hud.updateCoords(TickEvent())
		assertEquals("X: 0", firstRow())
	}

	@Test fun defaultLayoutAndExistingStylesRemainCompatible() = withHud { hud ->
		assertEquals("Coordinates", hud.id)
		assertEquals("Coordinates", hud.displayName)
		assertEquals(listOf("X: 0", "Y: 0", "Z: 0"), PositionSample().entries(hud.settings).map { it.text })
		assertEquals(32.0, hud.width, 0.0)
		assertEquals(39.0, hud.height, 0.0)
		hud.settings["tagColor"] = Color.ORANGE
		hud.settings["gpsColor"] = Color.CYAN
		val elements = content(hud).updateAllChildren()
		assertTrue(elements.filterIsInstance<TextElement>().filter { it.localName == "tag" }.all { it.color == Color.ORANGE })
		assertTrue(elements.filterIsInstance<TextElement>().filter { it.localName == "gps" }.all { it.color == Color.CYAN })
	}

	@Test fun dimensionConversionOnlyScalesXZBetweenOverworldAndNether() = withHud { hud ->
		val sample = PositionSample(80.0, 64.0, -160.0)
		hud.settings["dimensionMode"] = 1
		assertEquals(listOf("10", "64", "-20"), sample.entries(hud.settings).map { it.value })
		assertEquals(listOf("80", "64", "-160"), sample.copy(dimension = 1).entries(hud.settings).map { it.value })
		hud.settings["dimensionMode"] = 0
		assertEquals(listOf("640", "64", "-1280"), sample.copy(dimension = -1).entries(hud.settings).map { it.value })
		assertEquals(listOf("80", "64", "-160"), sample.entries(hud.settings).map { it.value })
		hud.settings["dimensionMode"] = 2
		assertEquals(listOf("80", "64", "-160"), sample.copy(dimension = -1).entries(hud.settings).map { it.value })
	}

	@Test fun directionsRespectExactCardinalsAndAllFourQuadrants() = withHud { hud ->
		hud.settings["showDirection"] = true
		for ((yaw, expected) in listOf(
			0.0 to ("" to "  (+)"), -90.0 to ("  (+)" to ""),
			90.0 to ("  (-)" to ""), 180.0 to ("" to "  (-)"),
			-135.0 to ("  (+)" to "  (-)"), -45.0 to ("  (+)" to "  (+)"),
			45.0 to ("  (-)" to "  (+)"), 135.0 to ("  (-)" to "  (-)"),
			720.0 to ("" to "  (+)"), -450.0 to ("  (+)" to ""),
		)) {
			val entries = PositionSample(yaw = yaw).entries(hud.settings)
			assertEquals("yaw=$yaw", expected, entries[0].direction to entries[2].direction)
			assertEquals("", entries[1].direction)
		}
	}

	@Test fun anglesWrapAndAllFieldsCanBeHiddenIndependently() = withHud { hud ->
		hud.settings["showYaw"] = true
		hud.settings["showPitch"] = true
		hud.settings["decimalPlaces"] = 1
		val sample = PositionSample(yaw = 225.0, pitch = -12.5)
		assertEquals(listOf("Yaw: -135.0", "Pitch: -12.5"), sample.entries(hud.settings).takeLast(2).map { it.text })
		hud.settings["showAxis"] = false
		assertTrue(sample.entries(hud.settings).all { it.label.isEmpty() })
		for (axis in listOf("X", "Y", "Z", "Yaw", "Pitch")) {
			hud.settings["show$axis"] = false
			assertFalse(sample.entries(hud.settings).any { it.axis == axis })
		}
		assertEquals(0.0, hud.width, 0.0)
		assertEquals(0.0, hud.height, 0.0)
		assertTrue(content(hud).updateAllChildren().isEmpty())
	}

	@Test fun decimalFormattingIsLocaleIndependentAndClampsIntegerCoordinates() = withHud { hud ->
		val previous = Locale.getDefault()
		try {
			Locale.setDefault(Locale.GERMANY)
			hud.settings["decimalPlaces"] = 2
			assertEquals("128.50", PositionSample.PREVIEW.entries(hud.settings)[0].value)
			hud.settings["decimalPlaces"] = 0
			assertEquals(Int.MAX_VALUE.toString(), PositionSample(x = 3e9).entries(hud.settings)[0].value)
			assertEquals(Int.MIN_VALUE.toString(), PositionSample(x = -3e9).entries(hud.settings)[0].value)
			assertEquals("-1", PositionSample(x = -1.5).entries(hud.settings)[0].value)
		} finally {
			Locale.setDefault(previous)
		}
	}

	@Test fun previewNeverOverwritesLiveDataAndHorizontalSizingMatchesRuns() = withHud { hud ->
		hud.showPreview = true
		hud.settings["decimalPlaces"] = 1
		hud.settings["displayMode"] = 1
		hud.settings["showDirection"] = true
		hud.settings["showYaw"] = true
		hud.settings["showPitch"] = true
		val expected = PositionSample.PREVIEW.entries(hud.settings).joinToString(", ") { it.text }
		assertEquals(expected.length * 6.0 + 8.0, hud.width, 0.0)
		assertEquals(17.0, hud.height, 0.0)
		val runs = content(hud).updateAllChildren().filterIsInstance<MultiTextElement>()
		assertEquals(expected, runs.joinToString("") { it.text })
		assertTrue(runs.all { it.top == 4.0 })
		for (run in runs) assertTrue(run.left + run.text.length * 6 <= hud.width - 4.0)
		hud.showPreview = false
		assertEquals("0.0", PositionSample().entries(hud.settings)[0].value)
		assertTrue(content(hud).updateAllChildren().filterIsInstance<MultiTextElement>().first().text.startsWith("X: 0.0"))
	}

	@Test fun verticalDirectionColumnIsAlignedAndFitsMeasuredWidth() = withHud { hud ->
		hud.showPreview = true
		hud.settings["showDirection"] = true
		val runs = content(hud).updateAllChildren().filterIsInstance<MultiTextElement>()
		val directions = runs.filter { it.localName.startsWith("direction") }
		assertEquals(2, directions.size)
		assertEquals(directions[0].left, directions[1].left, 0.0)
		assertEquals(listOf(4.0, 26.0), directions.map { it.top })
		for (run in runs) assertTrue(run.left + run.text.length * 6 <= hud.width - 4.0)
		hud.settings["alignDirection"] = false
		assertEquals(listOf("X: 129  (+)", "Y: 64", "Z: -256  (-)"), content(hud).updateAllChildren().filterIsInstance<MultiTextElement>().map { it.text })
	}

	@Test fun axisColorsOnlyAffectLabelsAndPreserveValueAndDirectionStyle() = withHud { hud ->
		hud.showPreview = true
		hud.settings["perAxisColors"] = true
		hud.settings["xColor"] = Color.MAGENTA
		hud.settings["xAlpha"] = 123
		hud.settings["gpsColor"] = Color.CYAN
		hud.settings["showDirection"] = true
		val texts = content(hud).updateAllChildren().filterIsInstance<TextElement>()
		assertEquals(Color(255, 0, 255, 123), texts.single { it.text == "X: " }.color)
		assertTrue(texts.filter { it.localName in listOf("gps", "direction") }.all { it.color == Color.CYAN })
	}

	private fun content(hud: CoordinatesHud) = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE).also(hud::buildContent)

	private fun withHud(test: (CoordinatesHud) -> Unit) = withDisplay {
		val hud = CoordinatesHud()
		try { test(hud) } finally { EventManager.unregister(hud) }
	}
}
