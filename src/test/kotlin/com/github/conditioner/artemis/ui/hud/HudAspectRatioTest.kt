package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.impl.clickrate.ClickRateHud
import com.github.conditioner.artemis.mod.impl.coordinates.CoordinatesHud
import com.github.conditioner.artemis.mod.impl.framerate.FrameRateHud
import com.github.conditioner.artemis.mod.impl.latency.LatencyHud
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.input.InputCodes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import java.awt.Color
import java.awt.image.BufferedImage
import org.junit.Assert.assertEquals
import org.junit.Test

class HudAspectRatioTest {
	@Test
	fun squareItemsRemainSquareOnWideTallAndRoundedGuiSizes() = withDisplay { display ->
		val hud = SquareHud()
		for ((width, height) in listOf(450.0 to 253.125, 480.0 to 300.0, 400.0 to 300.0, 640.0 to 270.0, 427.0 to 240.0)) {
			display.scaledWidth = width
			display.scaledHeight = height
			assertEquals(16.0 * width / 450.0, hud.realWidth, 1e-9)
			assertEquals("Square HUD at ${width}x$height", hud.realWidth, hud.realHeight, 1e-9)
		}
	}

	@Test
	fun bottomRightAnchorUsesTheSameUniformDimensionsAsTheEditor() = withDisplay { display ->
		display.scaledWidth = 480.0
		display.scaledHeight = 300.0
		val hud = SquareHud()
		hud.settings["scale"] = 1.5
		val position = ScreenPosition(1.0, 1.0, ScreenPosition.Anchor.BOTTOM_RIGHT)
		val size = hud.realWidth * 1.5
		assertEquals(480.0 - size, position.getAbsoluteX(hud), 1e-9)
		assertEquals(300.0 - size, position.getAbsoluteY(hud), 1e-9)
	}

	@Test
	fun numberHudsSizeToTheirContentWithFourPixelPaddingInBothModes() = withDisplay { display ->
		for ((hud, prefix, suffix, value) in listOf(
			ValueHud(ClickRateHud(), "CPS: ", " CPS", "0 | 0"),
			ValueHud(ReachDistanceHud(), "Reach: ", " blocks", "0.0"),
		)) {
			for (mode in 0..1) {
				hud.settings["mode"] = mode
				val text = if (mode == 0) "$prefix$value" else "$value$suffix"
				assertEquals(display.font.getStringWidth(text) + 8.0, hud.width, 0.0)
				assertEquals(17.0, hud.height, 0.0)
				val group = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
				hud.buildContent(group)
				val segments = group.updateAllChildren().filter { it.localName in listOf("tag", "cps", "ping", "reach") }
				assertEquals(4.0, segments.minOf { it.left }, 0.0)
				assertEquals(4.0, segments.first().top, 0.0)
			}
			assertEquals(128, hud.settings.getInt("backgroundalpha"))
			assertEquals(4.0, hud.settings.getDouble("backgroundradius"), 0.0)
		}
		val ping = LatencyHud()
		ping.settings["format"] = "#pingms (#avg / #high)"
		assertEquals(display.font.getStringWidth("-1ms (-1 / -1)") + 8.0, ping.width, 0.0)
		assertEquals(17.0, ping.height, 0.0)
		val pingGroup = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		ping.buildContent(pingGroup)
		val pingValue = pingGroup.updateAllChildren().single { it.localName == "ping" }
		assertEquals(4.0, pingValue.left, 0.0)
		assertEquals(4.0, pingValue.top, 0.0)
		assertEquals(128, ping.settings.getInt("backgroundalpha"))
		val cps = ClickRateHud()
		cps.showPreview = true
		cps.settings["hideafter"] = 0.1
		assertEquals(display.font.getStringWidth("9 | 4") + 8.0, cps.width, 0.0)
		val cpsGroup = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		cps.buildContent(cpsGroup)
		val previewValue = cpsGroup.updateAllChildren().single { it.localName == "cps" }
		assertEquals(4.0, previewValue.left, 0.0)
		assertEquals(4.0, previewValue.top, 0.0)
		val fps = FrameRateHud()
		fps.showPreview = true
		assertEquals(display.font.getStringWidth("FPS: 141") + 8.0, fps.width, 0.0)
		assertEquals(17.0, fps.height, 0.0)
		val coordinates = CoordinatesHud()
		assertEquals(display.font.getStringWidth("X: 0") + 8.0, coordinates.width, 0.0)
		assertEquals(39.0, coordinates.height, 0.0)
		val group = ElementGroup("root", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		coordinates.buildContent(group)
		val rows = group.updateAllChildren().filter { it is com.github.conditioner.artemis.ui.element.text.MultiTextElement }
		assertEquals(listOf(4.0, 15.0, 26.0), rows.map { it.top })
		assertEquals(listOf(4.0, 4.0, 4.0), rows.map { it.left })
	}

	@Test
	fun editorRendersActionsForEmptyEnabledModulesAndRemovesThemWhenDisabled() = withDisplay {
		val empty = object : HudMod(mapOf("enabled" to true), emptyList()) {
			override val width = 0.0
			override val height = 0.0
			override fun buildContent(group: ElementGroup) {}
		}
		val editor = HudEditorScreen(listOf(empty, SquareHud()))
		editor.preRender()
		editor.renderScreen()
		val actions = editor.updateAllChildren().filter { it.localName.startsWith("actions-") }
		assertEquals(2, actions.size)
		val remove = actions.single { it.localName.endsWith("REMOVE") }
		editor.mouseClicked(0, remove.left + 8.0, remove.top + 8.0)
		assertFalse(empty.settings.getBoolean("enabled"))
		editor.preRender()
		editor.renderScreen()
		assertFalse(editor.updateAllChildren().any { it.localName.startsWith("actions-") })
	}

	@Test
	fun editorRemoveDisablesOnlyFrontmostModuleAndIgnoresNonPrimaryClicks() = withDisplay {
		val back = SquareHud().apply { settings["enabled"] = true }
		val front = SquareHud().apply { settings["enabled"] = true }
		val editor = HudEditorScreen(listOf(back, front))
		// At (0, 0), the compact toolbar sits below the 16px module.
		editor.mouseClicked(1, 20.0, 26.0)
		assertTrue(front.settings.getBoolean("enabled"))
		editor.mouseClicked(0, 20.0, 26.0)
		assertFalse(front.settings.getBoolean("enabled"))
		assertTrue(back.settings.getBoolean("enabled"))
		editor.mouseClicked(0, 20.0, 26.0)
		assertFalse(back.settings.getBoolean("enabled"))
	}

	@Test
	fun editorSettingsReturnsToSameEditorWithoutDisablingOrMovingModule() = withDisplay {
		val hud = SquareHud().apply { settings["enabled"] = true }
		val position = hud.settings["position"]
		val editor = HudEditorScreen(listOf(hud))
		ScreenController.show(editor)
		try {
			editor.mouseClicked(0, 4.0, 26.0)
			val settings = ScreenController.inputScreen
			assertTrue(settings is ModSettingsScreen)
			settings!!.keyTyped(InputCodes.KeyMapping.KEY_ESCAPE, '\u0000', false)
			assertSame(editor, ScreenController.inputScreen)
			assertTrue(hud.settings.getBoolean("enabled"))
			assertSame(position, hud.settings["position"])
		} finally {
			ScreenController.activeScreens.filter { it !== editor && it is ModSettingsScreen }.forEach(ScreenController::close)
			ScreenController.close(editor)
		}
	}

	private data class ValueHud(val hud: HudMod, val prefix: String, val suffix: String, val value: String)

	private class SquareHud : HudMod(emptyMap(), emptyList()) {
		override val width = 16.0
		override val height = 16.0
		override fun buildContent(group: ElementGroup) {}
	}

}

internal fun withDisplay(test: (Display) -> Unit) {
	val version = ArtemisClient::class.java.getDeclaredField("version").apply { isAccessible = true }
	val adapter = GameVersion::class.java.getDeclaredField("adapter").apply { isAccessible = true }
	val installedRenderer = ScreenController::class.java.getDeclaredField("installedRenderer").apply { isAccessible = true }
	val previousRenderer = installedRenderer.get(null)
	val previousVersion = version.get(null)
	val previousAdapter = adapter.get(GameVersion.UNKNOWN)
	try {
		val display = Display()
		adapter.set(GameVersion.UNKNOWN, display)
		version.set(null, GameVersion.UNKNOWN)
		ScreenController.renderer = display.renderer
		test(display)
	} finally {
		version.set(null, previousVersion)
		adapter.set(GameVersion.UNKNOWN, previousAdapter)
		installedRenderer.set(null, previousRenderer)
	}
}

internal class Display : GamePlatform() {
	override var scaledWidth = 450.0
	override var scaledHeight = 253.125
	override val displayWidth = 960
	override val displayHeight = 600
	override val player: com.github.conditioner.artemis.platform.GamePlayer? = null
	override val items get() = error("Not needed")
	override val window get() = error("Not needed")
	override val renderer = object : GuiRenderer() {
		override val fontHeight = 9
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) {}
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) {}
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
	override val font = object : FontRenderer() {
		override val fontHeight = 9
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) = error("Not needed")
	}
	override val transformers = emptyList<com.github.conditioner.artemis.instrumentation.ClassTransformer>()
	override val currentScreen: Any? = null
	override val mouseX = 0.0
	override val mouseY = 0.0
	override fun displayScreen(screen: Any?) = error("Not needed")
	override fun openClientScreen() = error("Not needed")
	override fun pollMouseWheel() = 0
	override fun resourceLocation(path: String): Any = path
	override fun loadTexture(name: String, image: BufferedImage): Any = error("Not needed")
}
