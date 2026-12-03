package fixtures.gui

import com.github.conditioner.artemis.input.InputCodes.InputMapping
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.control.Button
import com.github.conditioner.artemis.ui.control.ColorPicker
import com.github.conditioner.artemis.ui.control.CycleButton
import com.github.conditioner.artemis.ui.control.HorizontalSlider
import com.github.conditioner.artemis.ui.control.InputControl
import com.github.conditioner.artemis.ui.control.InteractiveElement
import com.github.conditioner.artemis.ui.control.KeyBindingField
import com.github.conditioner.artemis.ui.control.TextField
import com.github.conditioner.artemis.ui.control.ToggleSwitch
import com.github.conditioner.artemis.ui.control.VerticalSlider
import com.github.conditioner.artemis.ui.element.ArcElement
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.GradientRectangleElement
import com.github.conditioner.artemis.ui.element.HollowArcElement
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.element.ItemElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.StatefulElement
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.ScissorClip
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color
import java.lang.reflect.InvocationTargetException
import java.util.Objects

/** Exercises real core elements through one typed, non-GL recording adapter. */
object GuiRendererFixture {
    @JvmStatic
    fun typedPrimitiveDrawing() {
        val renderer = installRenderer()
        val item = Any()
        // Anonymous subtypes must draw without dispatch depending on a class name.
        val rectangle = object : RectangleElement("rect", 1.0, 2.0, 4.0, 5.0, Color.RED) {}
        val root =
            group(
                rectangle,
                ArcElement("arc", 3.0, 4.0, 5.0, 10, 80, Color.BLUE),
                HollowArcElement("outline", 3.0, 4.0, 5.0, 10, 80, 1.5, Color.GREEN),
                GradientRectangleElement("gradient", 2.0, 3.0, 4.0, 5.0, Color.RED, Color.BLUE),
                ItemElement("item", 4.0, 5.0, item),
            )
        root.render()
        equal(5, renderer.calls.size)
        call(renderer, 0, "rectangle", 12.0, 26.0, 8.0, 15.0, Color.RED)
        call(renderer, 1, "arc", 26.0, 42.0, 10.0, 10, 80, Color.BLUE)
        call(renderer, 2, "hollowArc", 26.0, 42.0, 10.0, 10, 80, 3.0, Color.GREEN)
        call(renderer, 3, "gradient", 14.0, 29.0, 8.0, 15.0, Color.RED, Color.BLUE)
        call(renderer, 4, "item", item, 18.0, 35.0, 2.0, 3.0)
        number(10.0, root.getElement("arc")!!.width) // Arc bounds remain unscaled.
    }

    @JvmStatic
    fun typedImageRegion() {
        val renderer = installRenderer()
        val texture = Any()
        // Seed an already-uploaded opaque texture without a game or texture upload.
        val texturesField = ImageResources::class.java.getDeclaredField("TEXTURES")
        texturesField.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val textures = texturesField.get(null) as MutableMap<String, Any>
        val previous = textures.put("fixture-texture", texture)
        try {
            group(
                    ImageElement(
                        "image",
                        "fixture-texture",
                        1.0,
                        2.0,
                        4.0,
                        5.0,
                        6.0,
                        7.0,
                        8.0,
                        9.0,
                        64.0,
                        32.0,
                        Color.RED,
                    )
                )
                .render()
            call(
                renderer,
                0,
                "image",
                texture,
                12.0,
                26.0,
                8.0,
                15.0,
                6.0,
                7.0,
                8.0,
                9.0,
                64.0,
                32.0,
            )
        } finally {
            if (previous == null) textures.remove("fixture-texture")
            else textures["fixture-texture"] = previous
        }
    }

    @JvmStatic
    fun typedTextAndMetrics() {
        val renderer = installRenderer()
        val text = TextElement("text", "ab", 2.0, 4.0, 1.5, 0.5, Color.RED)
        group(text).render()
        number(42.0, text.width)
        number(13.5, text.height)
        call(renderer, 0, "text", "ab", 14.0, 32.0, 3.0, 1.5, Color.RED)
        renderer.calls.clear()
        val combined =
            MultiTextElement(
                "combined",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                TextElement("first", "a", 0.0, 0.0, 1.0, 1.0, Color.WHITE),
                TextElement("second", "bc", 0.0, 0.0, 1.0, 1.0, Color.BLUE),
            )
        combined.update(null, null, "screen")
        combined.render()
        equal("abc", combined.text)
        call(renderer, 0, "text", "a", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
        call(renderer, 1, "text", "bc", 7.0, 0.0, 1.0, 1.0, Color.BLUE)
    }

    @JvmStatic
    fun typedScissorAndFailureCleanup() {
        val renderer = installRenderer()
        val rectangle = RectangleElement("rect", 1.0, 2.0, 4.0, 5.0, Color.RED)
        val clip = ScissorClip(3.5, 4.5, 10.5, 20.5)
        rectangle.render(clip)
        call(renderer, 0, "enableScissor", 3.5, 4.5, 10.5, 20.5)
        call(renderer, 1, "rectangle", 1.0, 2.0, 4.0, 5.0, Color.RED)
        call(renderer, 2, "disableScissor")
        renderer.calls.clear()
        renderer.failDrawing = true
        try {
            group(rectangle).renderWith("rect", clip)
            throw AssertionError("Expected draw failure")
        } catch (expected: IllegalStateException) {
            equal("draw failed", expected.message)
        }
        equal(3, renderer.calls.size)
        call(renderer, 0, "enableScissor", 3.5, 4.5, 10.5, 20.5)
        call(renderer, 2, "disableScissor")
    }

    @JvmStatic
    fun widgetInputAndFrameState() {
        val renderer = installRenderer()
        val screen =
            object : Screen(false) {
                override fun renderScreen() {}
            }
        val slides =
            CycleButton(
                "slides",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                2,
                RectangleElement("background", 0.0, 0.0, 100.0, 20.0, Color.WHITE),
            )
        screen.addChild(slides)
        screen.mouseClicked(0, 1.0, 1.0)
        equal(1, slides.value)
        screen.preRender()
        val rebuilt =
            CycleButton(
                "slides",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                2,
                RectangleElement("background", 0.0, 0.0, 100.0, 20.0, Color.WHITE),
            )
        screen.addChild(rebuilt)
        equal(1, rebuilt.value)
        val textBox =
            TextField(
                "box",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                "placeholder",
                RectangleElement("background", 0.0, 0.0, 35.0, 20.0, Color.WHITE),
                TextElement("text", "", 0.0, 0.0, 1.0, 1.0, Color.WHITE),
            )
        screen.preRender()
        screen.addChild(textBox)
        screen.mouseClicked(0, 1.0, 1.0)
        screen.keyTyped(KeyMapping.KEY_A, 'a', false)
        screen.keyTyped(KeyMapping.KEY_B, 'b', false)
        screen.keyTyped(KeyMapping.KEY_BACKSPACE, '\b', false)
        equal("a", textBox.value)
        textBox.value = "abcdef"
        renderer.calls.clear()
        textBox.render()
        call(renderer, 1, "text", "bcdef", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
        val keySelect =
            KeyBindingField(
                "key",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                RectangleElement("background", 0.0, 0.0, 100.0, 20.0, Color.WHITE),
                TextElement("keyinput", "", 0.0, 0.0, 1.0, 1.0, Color.WHITE),
            )
        screen.preRender()
        screen.addChild(keySelect)
        screen.mouseClicked(0, 1.0, 1.0)
        screen.keyTyped(KeyMapping.KEY_A, 'a', false)
        equal(KeyMapping.KEY_A, keySelect.value)
        renderer.calls.clear()
        keySelect.render()
        call(renderer, 1, "text", "A", 47.0, 0.0, 1.0, 1.0, Color.WHITE)
    }

    @JvmStatic
    fun typedWidgetValueContracts() {
        installRenderer()
        // Concrete property assignments and non-null numeric reads compile without casts.
        val horizontal =
            HorizontalSlider("horizontal", 0.0, 0.0, 1.0, 1.0, Color.WHITE).apply { value = 0.25 }
        val vertical =
            VerticalSlider("vertical", 0.0, 0.0, 1.0, 1.0, Color.WHITE).apply { value = 0.75 }
        val cycle = CycleButton("cycle", 0.0, 0.0, 1.0, 1.0, Color.WHITE, 3).apply { value = 2 }
        val toggle =
            ToggleSwitch("toggle", 0.0, 0.0, 1.0, 1.0, Color.WHITE, 0, 10).apply { value = 1 }
        val key =
            KeyBindingField("key", 0.0, 0.0, 1.0, 1.0, Color.WHITE).apply {
                value = KeyMapping.KEY_A
            }
        val color =
            ColorPicker("color", 0.0, 0.0, 50.0, 50.0, 1.0, 1.0, "palette", 600.0, 400.0).apply {
                value = Color.RED
            }
        val text =
            TextField("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE, "placeholder").apply {
                value = "typed"
            }
        val horizontalValue: Double = horizontal.value
        val verticalValue: Double = vertical.value
        val cycleValue: Int = cycle.value
        val toggleValue: Int = toggle.value
        val keyValue: InputMapping? = key.value
        val colorValue: Color = color.value
        val textValue: String = text.value
        equal(0.25, horizontalValue)
        equal(0.75, verticalValue)
        equal(2, cycleValue)
        equal(1, toggleValue)
        equal(KeyMapping.KEY_A, keyValue)
        equal(Color.RED, colorValue)
        equal("typed", textValue)
        typedValue(horizontal, 0.5)
        typedValue(vertical, 0.5)
        typedValue(cycle, 1)
        typedValue(toggle, 0)
        typedValue(key, KeyMapping.KEY_B)
        typedValue(key, null)
        typedValue(color, Color.BLUE)
        typedValue(text, "updated")
    }

    private fun <T> typedValue(control: InputControl<T>, value: T) {
        control.value = value
        val actual: T = control.value
        equal(value, actual)
    }

    @JvmStatic
    fun explicitFrameStateContracts() {
        installRenderer()
        val original = statefulWidgets()
        val states =
            listOf(
                listOf<Any?>(true, 0.25),
                listOf<Any?>(true, 0.75),
                listOf<Any?>(2),
                listOf<Any?>(1, 123L, 4.5),
                listOf<Any?>(KeyMapping.KEY_A, true),
                listOf<Any?>(Color.RED, false, false, 3.0, 4.0),
                listOf<Any?>("saved", true),
            )
        val screen =
            object : Screen(false) {
                override fun renderScreen() {}
            }
        for (i in original.indices) {
            val widget = original[i] as StatefulElement
            equal(widget, widget.restoreState(states[i]))
            equal(states[i], widget.captureState())
            // Snapshots are independent lists, not live aliases.
            val snapshot = widget.captureState()
            snapshot[0] = null
            equal(states[i], widget.captureState())
        }
        screen.addChild(ElementGroup("nested", 0.0, 0.0, 1.0, 1.0, Color.WHITE, *original))
        screen.preRender()
        val rebuilt = statefulWidgets()
        screen.addChild(ElementGroup("nested", 0.0, 0.0, 1.0, 1.0, Color.WHITE, *rebuilt))
        for (i in rebuilt.indices) equal(
            states[i],
            (rebuilt[i] as StatefulElement).captureState(),
        )
        // Focus and selection, not just values, must survive frame rebuilding.
        val horizontal = rebuilt[0] as HorizontalSlider
        val vertical = rebuilt[1] as VerticalSlider
        horizontal.mouseDragged(0, 50.0, 0.0)
        vertical.mouseDragged(0, 0.0, 50.0)
        equal(0.5, horizontal.value)
        equal(0.5, vertical.value)
        val key = rebuilt[4] as KeyBindingField
        key.keyTyped(KeyMapping.KEY_B, 'b', false)
        equal(KeyMapping.KEY_B, key.value)
        val text = rebuilt[6] as TextField
        text.keyTyped(KeyMapping.KEY_A, 'a', false)
        equal("saveda", text.value)
    }

    private fun statefulWidgets(): Array<DrawableElement> =
        arrayOf(
            HorizontalSlider(
                "horizontal",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                RectangleElement("background", 0.0, 0.0, 100.0, 100.0, Color.WHITE),
            ),
            VerticalSlider(
                "vertical",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                RectangleElement("background", 0.0, 0.0, 100.0, 100.0, Color.WHITE),
            ),
            CycleButton("cycle", 0.0, 0.0, 1.0, 1.0, Color.WHITE, 3),
            ToggleSwitch("toggle", 0.0, 0.0, 1.0, 1.0, Color.WHITE, 0, 10),
            KeyBindingField("key", 0.0, 0.0, 1.0, 1.0, Color.WHITE),
            ColorPicker("color", 0.0, 0.0, 50.0, 50.0, 1.0, 1.0, "palette", 600.0, 400.0),
            TextField("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE, "placeholder"),
        )

    @JvmStatic
    fun explicitValuesOverrideOneStateRestore() {
        val slider =
            HorizontalSlider("slider", 0.0, 0.0, 1.0, 1.0, Color.WHITE).apply { value = 0.9 }
        val sliderState = listOf<Any?>(true, 0.2)
        equal(slider, slider.restoreState(sliderState))
        equal(0.9, slider.value)
        slider.restoreState(sliderState)
        equal(sliderState, slider.captureState())
        val key =
            KeyBindingField("key", 0.0, 0.0, 1.0, 1.0, Color.WHITE).apply {
                value = KeyMapping.KEY_A
            }
        val keyState = listOf<Any?>(KeyMapping.KEY_B, true)
        equal(key, key.restoreState(keyState))
        equal(KeyMapping.KEY_A, key.value)
        key.restoreState(keyState)
        equal(keyState, key.captureState())
    }

    @JvmStatic
    fun actionsAreInteractiveNotValues() {
        installRenderer()
        val actions = ArrayList<String>()
        val screen =
            object : Screen(false) {
                override fun renderScreen() {}

                override fun buttonPressed(name: String) {
                    actions.add(name)
                }
            }
        val action =
            Button(
                "apply",
                0.0,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                RectangleElement("background", 0.0, 0.0, 100.0, 20.0, Color.WHITE),
            )
        val interactive: InteractiveElement = action
        equal(false, InputControl::class.java.isInstance(action))
        for (method in Button::class.java.methods) {
            if (method.name == "getValue" || method.name == "setValue") {
                throw AssertionError("Actions must not expose value methods")
            }
        }
        screen.addChild(action)
        screen.mouseClicked(0, 1.0, 1.0)
        interactive.mouseClicked(1, 1.0, 1.0)
        screen.mouseClicked(0, 200.0, 200.0)
        equal(listOf("apply", "apply"), actions)
    }

    @JvmStatic
    fun rendererInstallation() {
        val renderer = installRenderer()
        equal(renderer, ScreenController.renderer)
        try {
            // Check Java extension null behaviour, independently of Kotlin type checking.
            try {
                ScreenController::class
                    .java
                    .getMethod("setRenderer", GuiRenderer::class.java)
                    .invoke(ScreenController, null as Any?)
            } catch (failure: InvocationTargetException) {
                throw failure.cause!!
            }
            throw AssertionError("Expected null renderer rejection")
        } catch (expected: NullPointerException) {
            // Generated setter diagnostics may change, but installation must not mutate.
        }
        equal(renderer, ScreenController.renderer)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        typedPrimitiveDrawing()
        typedImageRegion()
        typedTextAndMetrics()
        typedScissorAndFailureCleanup()
        widgetInputAndFrameState()
        rendererInstallation()
        typedWidgetValueContracts()
        explicitFrameStateContracts()
        explicitValuesOverrideOneStateRestore()
        actionsAreInteractiveNotValues()
        println("Passed 10 typed GUI renderer fixtures")
    }

    private fun installRenderer(): RecordingRenderer {
        val renderer = RecordingRenderer()
        ScreenController.renderer = renderer
        return renderer
    }

    private fun group(vararg children: DrawableElement): ElementGroup {
        val root = ElementGroup("root", 10.0, 20.0, 2.0, 3.0, Color.WHITE, *children)
        root.update(null, null, "screen")
        return root
    }

    private fun call(renderer: RecordingRenderer, index: Int, vararg expected: Any?) {
        equal(expected.asList(), renderer.calls[index])
    }

    private fun equal(expected: Any?, actual: Any?) {
        if (!Objects.equals(expected, actual))
            throw AssertionError("Expected $expected but was $actual")
    }

    private fun number(expected: Double, actual: Double) {
        if (Math.abs(expected - actual) > 0.000001 || actual.isNaN()) {
            throw AssertionError("Expected $expected but was $actual")
        }
    }

    private class RecordingRenderer : GuiRenderer() {
        val calls = ArrayList<List<Any?>>()
        var failDrawing = false

        private fun record(vararg call: Any?) {
            calls.add(call.asList())
            if (failDrawing) throw IllegalStateException("draw failed")
        }

        override fun drawRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            color: Color,
        ) {
            record("rectangle", x, y, width, height, color)
        }

        override fun drawGradientRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            top: Color,
            bottom: Color,
        ) {
            record("gradient", x, y, width, height, top, bottom)
        }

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
            record(
                "image",
                image,
                x,
                y,
                width,
                height,
                u,
                v,
                regionWidth,
                regionHeight,
                textureWidth,
                textureHeight,
            )
        }

        override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {
            record("item", item, x, y, scaleX, scaleY)
        }

        override fun drawArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            color: Color,
        ) {
            record("arc", x, y, radius, start, end, color)
        }

        override fun drawHollowArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            thickness: Double,
            color: Color,
        ) {
            record("hollowArc", x, y, radius, start, end, thickness, color)
        }

        override fun drawString(
            text: String,
            x: Double,
            y: Double,
            scaleX: Double,
            scaleY: Double,
            color: Color,
        ) {
            record("text", text, x, y, scaleX, scaleY, color)
        }

        override fun getStringWidth(text: String) = text.length * 7

        override val fontHeight = 9

        override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {
            calls.add(listOf("enableScissor", x, y, width, height))
        }

        override fun disableScissor() {
            calls.add(listOf("disableScissor"))
        }
    }
}
