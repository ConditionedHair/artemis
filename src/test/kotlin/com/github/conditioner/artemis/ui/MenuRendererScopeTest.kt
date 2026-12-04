package com.github.conditioner.artemis.ui

import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.withDisplay
import com.github.conditioner.artemis.ui.screen.LegacySettingsView
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.HudEditorScreen
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class MenuRendererScopeTest {
	@Test
	fun recordingRenderersDefaultToThemselves() {
		val renderer = RecordingRenderer()
		assertSame(renderer, renderer.menuRenderer)
	}

	@Test
	fun selectsMenuFontDuringRetainedBuildAndRestoresAfterFailure() {
		val menu = RecordingRenderer()
		val base = RecordingRenderer(menu)
		val failure = IllegalStateException("build failure")
		val screen = object : MenuScreen(true) {
			override val title = "Menu"
			override fun buildMenu() {
				assertSame(menu, ScreenController.renderer)
				throw failure
			}
		}
		withScreens(base, screen) {
			assertSame(base, ScreenController.renderer)
			try {
				ScreenController.render(RenderGuiEvent())
				throw AssertionError("Expected build failure")
			} catch (actual: IllegalStateException) {
				assertSame(failure, actual)
			}
			assertEquals(1, menu.layers)
			assertEquals(0, base.layers)
			assertSame(base, ScreenController.renderer)
		}
	}

	@Test
	fun scopesEditorChromeButNotHudOrExternalLegacyScreens() {
		val menu = RecordingRenderer()
		val base = RecordingRenderer(menu)
		fun legacy() = object : Screen(false) {
			override fun renderScreen() {
				assertSame(base, ScreenController.renderer)
			}
		}
		val editor = object : HudEditorScreen(emptyList()) {
			override fun preRender() {
				assertSame(menu, ScreenController.renderer)
			}
			override fun renderScreen() {
				assertSame(menu, ScreenController.renderer)
			}
		}
		withScreens(base, legacy(), editor, legacy()) {
			ScreenController.render(RenderGuiEvent())
			assertEquals(2, base.layers)
			assertEquals(1, menu.layers)
			assertSame(base, ScreenController.renderer)
		}
	}

	@Test
	fun embeddedLegacySettingsBuildAndDrawWithTheirOriginalFontMetrics() = withDisplay {
		val menu = RecordingRenderer(characterWidth = 3)
		val base = RecordingRenderer(menu, characterWidth = 8)
		var builds = 0
		val declaration = object : SettingsContent("Legacy", 20.0) {
			override fun buildContent(group: ElementGroup, width: Double, mod: ConfigurableMod, firstLoad: Boolean) {
				assertSame(base, ScreenController.renderer)
				assertEquals(48, ScreenController.renderer.getStringWidth("Legacy"))
				builds++
				group.addChild(TextElement("label", "Legacy", 0.0, 0.0, 1.0, 1.0, Color.WHITE))
			}
		}
		val screen = object : MenuScreen(true) {
			override val title = "Modern"
			override fun buildMenu() {
				content.add(LegacySettingsView(declaration, ConfigurableMod(emptyMap(), emptyList()), 180.0))
			}
		}
		withScreens(base, screen) {
			ScreenController.render(RenderGuiEvent())
			assertEquals(1, builds)
			org.junit.Assert.assertTrue(base.drawn.contains("Legacy"))
			org.junit.Assert.assertFalse(menu.drawn.contains("Legacy"))
			org.junit.Assert.assertTrue(menu.drawn.contains("Modern"))
			assertSame(base, ScreenController.renderer)
		}
	}

	private fun withScreens(renderer: GuiRenderer, vararg selected: Screen, block: () -> Unit) {
		// Seed only the render stack, without opening a native game input screen.
		fun field(name: String) = ScreenController::class.java.getDeclaredField(name).apply { isAccessible = true }
		val screensField = field("screens")
		@Suppress("UNCHECKED_CAST")
		val screens = screensField.get(null) as MutableList<Screen>
		val previousScreens = screens.toList()
		val installed = field("installedRenderer")
		val previousRenderer = installed.get(null)
		val needsUpdate = field("inputScreenNeedsUpdate")
		val previousUpdate = needsUpdate.getBoolean(null)
		try {
			screens.clear()
			screens.addAll(selected)
			needsUpdate.setBoolean(null, false)
			ScreenController.renderer = renderer
			block()
		} finally {
			screens.clear()
			screens.addAll(previousScreens)
			installed.set(null, previousRenderer)
			needsUpdate.setBoolean(null, previousUpdate)
		}
	}

	private class RecordingRenderer(private val menu: GuiRenderer? = null, private val characterWidth: Int = 6) : GuiRenderer() {
		var layers = 0
		val drawn = mutableListOf<String>()
		override val menuRenderer: GuiRenderer
			get() = menu ?: super.menuRenderer
		override val fontHeight = 12
		override fun beginScreenLayer() { layers++ }
		override fun getStringWidth(text: String) = text.length * characterWidth
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) { drawn.add(text) }
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) {}
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
}
