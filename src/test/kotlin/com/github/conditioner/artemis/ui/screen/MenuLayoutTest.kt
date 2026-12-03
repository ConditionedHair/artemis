package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.*
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import java.awt.Color
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Menu geometry and interaction without a game singleton or an OpenGL context. */
class MenuLayoutTest {
    private val renderer = RecordingRenderer()

    @Before
    fun uploadIconAtlasWithoutOpenGL() {
        val resource = javaClass.getResource("/${UiIcon.RESOURCE}")!!
        ImageResources.addResourceToLoad(resource, resource.openStream())
        ImageResources.uploadPending { name, _ -> name }
    }

    @Test
    fun catalogCardsAreCompactAndControlsStayInsideEachCard() {
        val (_, root) = build(ModCatalogScreen(modules(), true))
        val grid = descendants(root).filterIsInstance<Grid>().single()
        assertEquals(3, grid.columns)
        assertEquals(56.0, grid.children.first().measuredHeight, 0.0)
        for (card in grid.children) {
            for (child in (card as Box).children) {
                assertTrue(child.left >= card.left)
                assertTrue(child.right <= card.right)
                assertTrue(child.bottom <= card.bottom)
            }
        }
    }

    @Test
    fun searchIsTrimmedCaseInsensitiveAndHasAnEmptyState() {
        val (scene, root) = build(ModCatalogScreen(modules(), true))
        val search = descendants(root).filterIsInstance<TextField>().single()
        val grid = descendants(root).filterIsInstance<Grid>().single()
        val scroll = descendants(root).filterIsInstance<Scroll>().single()
        scroll.offset = 50.0
        search.onValueChange("  aRmOr  ")
        scene.render(renderer)
        assertEquals(1, grid.children.count { it.visible })
        assertEquals(0.0, scroll.offset, 0.0)
        search.onValueChange("nothing matches")
        scene.render(renderer)
        assertTrue(grid.children.none { it.visible })
        assertTrue(
            descendants(root)
                .filterIsInstance<Text>()
                .single {
                    it.text.startsWith("No modules")
                }
                .visible
        )
        search.onValueChange("")
        scene.render(renderer)
        assertTrue(grid.children.all { it.visible })
    }

    @Test
    fun returningFromSettingsPreservesTheCatalogAndSearch() {
        val catalog = ModCatalogScreen(modules(), true)
        val (_, root) = build(catalog)
        val search = descendants(root).filterIsInstance<TextField>().single()
        search.value = "Armor"
        search.onValueChange(search.value)
        ScreenController.show(catalog)
        try {
            descendants(root).filterIsInstance<IconButton>().first().onClick()
            val settings = ScreenController.inputScreen as ModSettingsScreen
            assertFalse(ScreenController.activeScreens.contains(catalog))
            settings.keyTyped(KeyMapping.KEY_ESCAPE, '\u0000', false)
            assertSame(catalog, ScreenController.inputScreen)
            assertEquals("Armor", search.value)
        } finally {
            ScreenController.activeScreens.toList().forEach(ScreenController::close)
        }
    }

    @Test
    fun settingsControlsUseAlignedCompactRowsAndColorExpansion() {
        val mod =
            ConfigurableMod(
                mapOf(
                    "smooth" to 0,
                    "mode" to 0,
                    "color" to Color.WHITE,
                    "alpha" to 255,
                    "chroma" to false,
                ),
                emptyList(),
            )
        val root =
            Column().apply {
                width = 380.0
                add(BooleanSettingControl("Smooth FPS", "smooth").createView(mod, width))
                add(
                    ChoiceSettingControl("Mode", 15.0, "mode", "FPS: 60", "60 FPS")
                        .createView(mod, width)
                )
                add(
                    ColorSettingControl("Background color", "color", "alpha", "chroma")
                        .createView(mod, width)
                )
            }
        val scene = Scene(root)
        scene.render(renderer)
        val rows = descendants(root).filterIsInstance<Row>().filter { it.effectiveVisible }
        assertEquals(3, rows.size)
        rows.forEach {
            assertEquals(32.0, it.measuredHeight, 0.0)
            assertEquals(it.right - 6.0, it.children.last().right, 0.0)
        }
        val toggle = descendants(root).filterIsInstance<Toggle>().first()
        toggle.onClick()
        assertEquals(1, mod.settings.getInt("smooth"))
        val edit = descendants(root).filterIsInstance<Button>().single { it.text == "Edit >" }
        edit.onClick()
        scene.render(renderer)
        assertEquals("Done", edit.text)
        assertTrue(descendants(root).filterIsInstance<ColorField>().single().effectiveVisible)
    }

    @Test
    fun switchSupportsPointerAndKeyboardWithoutCheckboxGlyphs() {
        val changes = mutableListOf<Boolean>()
        val toggle = Toggle(false) { changes.add(it) }
        val root = Box().apply { add(toggle) }
        val scene = Scene(root)
        scene.render(renderer)
        scene.pointerDown(0, 15.0, 10.0)
        scene.pointerUp(0, 15.0, 10.0)
        assertTrue(toggle.checked)
        scene.keyTyped(KeyMapping.KEY_SPACE, ' ', false)
        assertFalse(toggle.checked)
        assertEquals(listOf(true, false), changes)
        assertFalse(renderer.text.any { it.contains("[x]") || it.contains("[ ]") })
    }

    @Test
    fun smallViewportsScaleDrawingAndCardHitTargetsTogether() {
        val screen = ModCatalogScreen(modules(), true)
        val (scene, root) = build(screen, 220.0, 160.0)
        val toggle = descendants(root).filterIsInstance<Toggle>().first()
        assertTrue(toggle.left >= 8.0)
        assertTrue(toggle.right <= 212.0)
        scene.pointerDown(0, (toggle.left + toggle.right) / 2, (toggle.top + toggle.bottom) / 2)
        scene.pointerUp(0, (toggle.left + toggle.right) / 2, (toggle.top + toggle.bottom) / 2)
        assertTrue(toggle.checked)
    }

    @Test
    fun cardsDrawModuleIconsAndCogsWithSeparateHitTargets() {
        val mods = modules()
        val catalog = ModCatalogScreen(mods, true)
        val (scene, root) = build(catalog)
        val icons = descendants(root).filterIsInstance<Icon>()
        val cogs = descendants(root).filterIsInstance<IconButton>()
        val toggles = descendants(root).filterIsInstance<Toggle>()
        assertEquals(mods.size, icons.size)
        assertEquals(mods.size, cogs.size)
        assertTrue(cogs.all { it.icon == UiIcon.SETTINGS && it.tooltip == "Settings" })
        cogs.zip(toggles).forEach { (cog, toggle) ->
            assertEquals(28.0, cog.measuredWidth, 0.0)
            assertEquals(28.0, cog.measuredHeight, 0.0)
            assertTrue(cog.right < toggle.left)
        }
        assertEquals(mods.size * 2, renderer.images.size)
        assertFalse(renderer.text.any { it == "Settings >" })
        scene.pointerMove(cogs.first().left + 1, cogs.first().top + 1)
        scene.render(renderer)
        assertTrue(renderer.text.contains("Settings"))
        ScreenController.show(catalog)
        try {
            val cog = cogs.first()
            scene.pointerDown(0, cog.left + 10, cog.top + 10)
            scene.pointerUp(0, cog.left + 10, cog.top + 10)
            assertTrue(ScreenController.inputScreen is ModSettingsScreen)
            assertFalse(mods.first().mod.settings.getBoolean("enabled"))
        } finally {
            ScreenController.activeScreens.toList().forEach(ScreenController::close)
        }
    }

    @Test
    fun monochromeControlsKeepWhiteContentLegibleWhenFocusedOrChecked() {
        val toggle = Toggle(true)
        val button = Button("Close")
        val root =
            Row().apply {
                add(toggle)
                add(button)
            }
        val scene = Scene(root)
        scene.focus(button)
        scene.render(renderer)
        assertTrue(renderer.rectangles.any { it == Theme.background })
        assertTrue(renderer.rectangles.any { it == Theme.hover })
        assertFalse(renderer.rectangles.any { it.red != it.green || it.green != it.blue })
        assertEquals(Color.WHITE, Theme.text)
        assertTrue(Theme.surface.red < 50)
        assertTrue(Theme.background.red < Theme.surface.red)
    }

    private fun modules(): List<LoadedMod<ConfigurableMod>> =
        listOf(
                "Armor",
                "CPS",
                "FOV Modifier",
                "FPS",
                "GPS",
                "Item Physics",
                "Keystrokes",
                "Old Animations",
                "Ping",
                "Potion Effects",
                "Sprint",
                "Zoom",
            )
            .map { name ->
                object : LoadedMod<ConfigurableMod> {
                    override val displayName = name
                    override val id = name
                    override val mod = ConfigurableMod(emptyMap(), emptyList())
                    override val supportedVersions = arrayOf("1.8.9")
                }
            }

    private fun build(
        screen: MenuScreen,
        width: Double = 420.0,
        height: Double = 280.0,
    ): Pair<Scene, Box> {
        ScreenController.renderer = renderer
        MenuScreen::class
            .java
            .getDeclaredMethod("buildContent")
            .apply { isAccessible = true }
            .invoke(screen)
        MenuScreen::class
            .java
            .getDeclaredMethod(
                "updateContent",
                Double::class.javaPrimitiveType,
                Double::class.javaPrimitiveType,
            )
            .apply { isAccessible = true }
            .invoke(screen, width, height)
        val root =
            RetainedScreen::class
                .java
                .getDeclaredField("root")
                .apply { isAccessible = true }
                .get(screen) as Box
        val scene =
            RetainedScreen::class
                .java
                .getDeclaredField("scene")
                .apply { isAccessible = true }
                .get(screen) as Scene
        root.width = width
        root.height = height
        scene.render(renderer)
        return scene to root
    }

    private fun descendants(element: Element): List<Element> =
        listOf(element) +
            if (element is Container) element.children.flatMap(::descendants) else emptyList()

    private class RecordingRenderer : GuiRenderer() {
        val text = mutableListOf<String>()
        val rectangles = mutableListOf<Color>()
        val images = mutableListOf<Double>()
        override val fontHeight = 9

        override fun getStringWidth(text: String) = text.length * 6

        override fun drawString(
            text: String,
            x: Double,
            y: Double,
            scaleX: Double,
            scaleY: Double,
            color: Color,
        ) {
            this.text.add(text)
        }

        override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}

        override fun disableScissor() {}

        override fun drawRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            color: Color,
        ) {
            rectangles.add(color)
        }

        override fun drawGradientRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            top: Color,
            bottom: Color,
        ) {}

        override fun drawImage(
            image: Any?,
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            u: Double,
            v: Double,
            regionWidth: Double,
            regionHeight: Double,
            textureWidth: Double,
            textureHeight: Double,
        ) {
            assertEquals(UiIcon.RESOURCE, image)
            assertEquals(1824.0, textureWidth, 0.0)
            assertEquals(96.0, textureHeight, 0.0)
            images.add(u)
        }

        override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}

        override fun drawArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            color: Color,
        ) {}

        override fun drawHollowArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            thickness: Double,
            color: Color,
        ) {}
    }
}
