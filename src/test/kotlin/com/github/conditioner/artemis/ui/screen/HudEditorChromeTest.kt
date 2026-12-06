package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.withDisplay
import com.github.conditioner.artemis.ui.retained.Theme
import org.junit.Assert.*
import org.junit.Test

/** Chrome geometry, paint and input must agree without changing the modules underneath. */
class HudEditorChromeTest {
	@Test
	fun renderedDockMatchesActionGeometryAndKeepsLabelsInsideSmallViewports() = withDisplay { display ->
		for ((width, height) in listOf(450.0 to 253.125, 100.0 to 60.0, 10.0 to 10.0)) {
			display.scaledWidth = width
			display.scaledHeight = height
			val editor = HudEditorScreen(emptyList())
			editor.preRender()
			editor.renderScreen()
			editor.updateAllChildren()
			val chrome = HudEditorScreen.chromeLayout(width, height)
			for (action in HudEditorScreen.DockAction.entries) {
				val path = "screen.editor-dock.${action.name.lowercase()}"
				val rect = chrome.action(action)
				val control = checkNotNull(editor.getElement("$path.control.rect1"))
				assertEquals(rect.x, control.left, 1e-9)
				assertEquals(rect.width, control.width, 1e-9)
				val label = editor.getElement("$path.label") as TextElement
				assertTrue(label.left >= rect.x - 1e-9)
				assertTrue(label.top >= rect.y - 1e-9)
				assertTrue(label.right <= rect.x + rect.width + 1e-9)
				assertTrue(label.bottom <= rect.y + rect.height + 1e-9)
			}
			for (label in editor.updateAllChildren().filterIsInstance<TextElement>()) {
				assertTrue(label.left >= 0.0 && label.top >= 0.0)
				assertTrue(label.right <= width + 1e-9 && label.bottom <= height + 1e-9)
			}
		}
	}

	@Test
	fun editorHasNoHeaderCardAndRetainsItsActionDock() = withDisplay {
		val editor = HudEditorScreen(emptyList())
		editor.preRender()
		editor.renderScreen()
		assertFalse(editor.updateAllChildren().any { it.name?.startsWith("screen.editor-header") == true })
		assertNotNull(editor.getElement("screen.editor-dock"))
		assertNotNull(editor.getElement("screen.editor-dock.modules"))
		assertNotNull(editor.getElement("screen.editor-dock.done"))
	}

	@Test
	fun dockPaddingBlocksDraggingButTheTopOfTheWorldRemainsEditable() = withDisplay { display ->
		val hud = FullScreenHud()
		val editor = HudEditorScreen(listOf(hud))
		val chrome = HudEditorScreen.chromeLayout(display.scaledWidth, display.scaledHeight)
		editor.mouseClicked(0, 225.0, 125.0)
		assertSame(hud, draggedMod(editor))
		editor.mouseReleased(0, 225.0, 125.0)
		editor.mouseClicked(0, chrome.dock.x + 1.0, chrome.dock.y + 1.0)
		assertNull(draggedMod(editor))
		editor.mouseClicked(0, display.scaledWidth / 2 - 70.0, 13.0)
		assertSame(hud, draggedMod(editor))
	}

	@Test
	fun doneIsPrimaryOnlyAndClosesThroughTheSavingLifecycle() = withDisplay { display ->
		var exits = 0
		val editor = object : HudEditorScreen(emptyList()) {
			override fun exit() {
				exits++
				super.exit()
			}
		}
		ScreenController.show(editor)
		try {
			val done = HudEditorScreen.chromeLayout(display.scaledWidth, display.scaledHeight).action(HudEditorScreen.DockAction.DONE)
			editor.mouseClicked(1, done.x + 1.0, done.y + 1.0)
			assertSame(editor, ScreenController.inputScreen)
			assertEquals(0, exits)
			editor.mouseClicked(0, done.x + 1.0, done.y + 1.0)
			assertFalse(ScreenController.activeScreens.contains(editor))
			assertEquals(1, exits)
		} finally {
			ScreenController.close(editor)
		}
	}

	@Test
	fun modulesDockActionStillOpensTheCatalogAndDoesNotStartADrag() = withDisplay { display ->
		val editor = HudEditorScreen(listOf(FullScreenHud()))
		val previous = ScreenController.activeScreens
		ScreenController.show(editor)
		try {
			val modules = HudEditorScreen.chromeLayout(display.scaledWidth, display.scaledHeight).action(HudEditorScreen.DockAction.MODULES)
			editor.mouseClicked(0, modules.x + 1.0, modules.y + 1.0)
			assertTrue(ScreenController.inputScreen is ModCatalogScreen)
			assertFalse(ScreenController.activeScreens.contains(editor))
			assertNull(draggedMod(editor))
		} finally {
			ScreenController.activeScreens.filter { it !in previous }.forEach(ScreenController::close)
		}
	}

	@Test
	fun overlaysUseSharedLavenderBordersWithoutTintingHudBodies() = withDisplay {
		val hud = FullScreenHud()
		val editor = HudEditorScreen(listOf(hud))
		editor.mouseClicked(0, 225.0, 125.0)
		editor.preRender()
		editor.renderScreen()
		val elements = editor.updateAllChildren()
		assertFalse(elements.any { it.name == "screen.group.rect" })
		assertEquals(Theme.accent, editor.getElement("screen.group.border")!!.color)
		val handles = elements.filterIsInstance<RectangleElement>().filter { it.localName in listOf("1", "2", "3", "4") }
		assertEquals(4, handles.size)
		assertTrue(handles.all {
			it.color.red == Theme.accent.red && it.color.green == Theme.accent.green && it.color.blue == Theme.accent.blue
		})
		assertEquals(1.0, hud.settings.getDouble("scale"), 0.0)
		// Rendering without a drag must not rewrite module settings.
		editor.mouseReleased(0, 225.0, 125.0)
		val savedPosition = hud.settings["position"]
		editor.preRender()
		editor.renderScreen()
		assertSame(savedPosition, hud.settings["position"])
	}

	@Test
	fun aSmallModuleAtTheFormerHeaderLocationCanStillBeMoved() = withDisplay { display ->
		val x = display.scaledWidth / 2 - 25
		val y = 12.0
		val mod = object : HudMod(mapOf("enabled" to true), emptyList()) {
			override val width = 50.0
			override val height = 16.0
			override fun buildContent(group: ElementGroup) {}
		}
		mod.settings["position"] = com.github.conditioner.artemis.mod.ScreenPosition(
			x / display.scaledWidth,
			y / display.scaledHeight,
			com.github.conditioner.artemis.mod.ScreenPosition.Anchor.TOP_LEFT,
		)
		val editor = HudEditorScreen(listOf(mod))
		editor.mouseClicked(0, x + 20, y + 8)
		assertSame(mod, draggedMod(editor))
	}

	private fun draggedMod(editor: HudEditorScreen): Any? = HudEditorScreen::class.java.getDeclaredField("draggedMod").apply {
		isAccessible = true
	}.get(editor)

	private class FullScreenHud : HudMod(mapOf("enabled" to true), emptyList()) {
		override val width = 450.0
		override val height = 253.125
		override fun buildContent(group: ElementGroup) {}
	}
}
