package fixtures.gui

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.ChromaTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.render.RenderAdjustment
import java.awt.Color
import java.lang.reflect.InvocationTargetException
import java.util.Objects

/** Runs inside the artifact loader, using only JDK assertions and non-GL drawables. */
object GuiLayoutFixture {
    @JvmStatic
    fun layoutComposition() {
        val leaf = Probe("leaf", 2.0, 4.0, 1.5, 0.5, 6.0, 8.0, Color(64, 255, 128, 128))
        val panel = ElementGroup("panel", 5.0, 7.0, 0.5, 2.0, Color(255, 128, 128), leaf)
        val root = ElementGroup("root", 10.0, 20.0, 2.0, 3.0, Color(128, 200, 255, 128), panel)
        equal(null, leaf.name)
        root.update(null, null, "screen")
        number(22.0, leaf.left)
        number(65.0, leaf.top)
        number(1.5, leaf.xScale)
        number(3.0, leaf.yScale)
        number(31.0, leaf.right)
        number(89.0, leaf.bottom)
        number(21.0, root.width)
        number(69.0, root.height)
        equal(Color(32, 100, 64, 64), leaf.color)
        equal("screen.root.panel.leaf", leaf.name)
        equal(leaf, root.getElement("panel.leaf"))
        equal(null, root.getElement("absent"))
        number(2.0, leaf.localX)
        number(0.5, leaf.localScaleY)
    }

    @JvmStatic
    fun cacheAndBindingCompatibility() {
        val leaf = probe("leaf")
        val branch = group("branch", leaf)
        val root = group("root")
        equal(listOf(branch, leaf), root.addChild(branch))
        val sibling = probe("sibling")
        root.addChild(sibling)
        equal(listOf(leaf, branch, sibling), root.updateAllChildren())
        root.update(null, null, "screen")
        val late = probe("late")
        branch.addChild(late)
        equal("screen.root.branch.late", late.name)
        equal(null, root.getElement("branch.late")) // Ancestor caches require explicit refresh.
        root.updateAllChildren()
        equal(late, root.getElement("branch.late"))
        branch.removeChild(leaf)
        equal(leaf, root.getElement("branch.leaf"))
        root.updateAllChildren()
        equal(null, root.getElement("branch.leaf"))
        val other = group("other")
        other.update(null, null, "screen")
        other.addChild(late) // Already updated elements are not rebound.
        equal("screen.root.branch.late", late.name)
        other.update(null, null, "screen")
        equal("screen.other.late", late.name)
        late.parent = null
        equal("screen.other.late", late.name) // Layout-only reparenting retains names.
    }

    @JvmStatic
    fun boundsAndHover() {
        val root = group("root")
        number(0.0, root.width)
        number(0.0, root.height)
        root.addChild(Probe("negative", -10.0, -20.0, 1.0, 1.0, 2.0, 3.0, Color.WHITE))
        root.update(null, null, "screen")
        number(0.0, root.width)
        number(0.0, root.height)
        val leaf = Probe("leaf", 10.0, 20.0, 1.0, 1.0, 6.0, 8.0, Color.WHITE)
        equal(true, leaf.isHovered(11.0, 21.0))
        equal(false, leaf.isHovered(10.0, 21.0))
        equal(false, leaf.isHovered(16.0, 21.0))
        equal(false, leaf.isHovered(11.0, 20.0))
        equal(false, leaf.isHovered(11.0, 28.0))
    }

    @JvmStatic
    fun typedLayoutProperties() {
        val leaf = probe("leaf")
        leaf.localX = 9.0
        leaf.localY = 7.0
        leaf.setLocalScale(1.5, 2.0)
        leaf.localColor = Color.RED
        number(9.0, leaf.localX)
        number(7.0, leaf.localY)
        number(1.5, leaf.localScaleX)
        number(2.0, leaf.localScaleY)
        equal(Color.RED, leaf.localColor)
        equal("leaf", leaf.localName)
        try {
            // Exercise the Java/JVM null boundary even when Kotlin declares a non-null type.
            invokeNull(DrawableElement::class.java, "setLocalColor", Color::class.java, leaf)
            throw AssertionError("Expected null color rejection")
        } catch (expected: NullPointerException) {
            // Invalid input cannot enter the render tree or mutate the previous colour.
            equal(Color.RED, leaf.localColor)
        }
    }

    @JvmStatic
    fun renderingAndCleanup() {
        val events = ArrayList<String>()
        val background = probe("backgroundBadge")
        val foreground = probe("foreground")
        background.events = events
        foreground.events = events
        val root = group("root", background, foreground)
        root.update(null, null, "screen")
        val first = adjustment("first", events)
        val second = adjustment("second", events)
        root.renderWith("background", first, second)
        equal(listOf("+first", "+second", "backgroundBadge", "-first", "-second"), events)
        events.clear()
        root.renderWithout("background", first, second)
        equal(listOf("+first", "+second", "foreground", "-first", "-second"), events)
        events.clear()
        root.render()
        equal(listOf("backgroundBadge", "foreground"), events)
        foreground.fail = true
        events.clear()
        expectDrawFailure { foreground.render(first, second) }
        equal(listOf("+first", "+second", "foreground", "-first", "-second"), events)
        events.clear()
        expectDrawFailure { root.renderWith("foreground", first, second) }
        equal(listOf("+first", "+second", "foreground", "-first", "-second"), events)
        events.clear()
        expectDrawFailure { root.renderWithout("background", first, second) }
        equal(listOf("+first", "+second", "foreground", "-first", "-second"), events)
    }

    @JvmStatic
    fun chromaCopyPreservesLocalIdentityAndLayout() {
        val original = TextElement("label", "Text", 3.0, 4.0, 1.5, 2.0, Color(10, 20, 30, 40))
        val copy = ChromaTextElement.fromTextElement(original, 4000)
        equal("label", copy.localName)
        equal("Text", copy.text)
        number(3.0, copy.localX)
        number(4.0, copy.localY)
        number(1.5, copy.localScaleX)
        number(2.0, copy.localScaleY)
    }

    @JvmStatic
    fun nullChildDoesNotPoisonLayout() {
        val leaf = probe("leaf")
        val root = group("root", leaf)
        try {
            invokeNull(ElementGroup::class.java, "addChild", DrawableElement::class.java, root)
            throw AssertionError("Expected null child rejection")
        } catch (expected: NullPointerException) {
            // Rejection must leave the existing layout intact.
        }
        equal(listOf(leaf), root.updateAllChildren())
        root.update(null, null, "screen")
        number(6.0, root.width)
    }

    private fun invokeNull(type: Class<*>, method: String, parameter: Class<*>, receiver: Any) {
        try {
            type.getMethod(method, parameter).invoke(receiver, null as Any?)
        } catch (failure: InvocationTargetException) {
            throw failure.cause!!
        }
    }

    private fun group(name: String, vararg children: DrawableElement) =
        ElementGroup(name, 0.0, 0.0, 1.0, 1.0, Color.WHITE, *children)

    private fun probe(name: String) = Probe(name, 0.0, 0.0, 1.0, 1.0, 6.0, 8.0, Color.WHITE)

    private fun adjustment(name: String, events: MutableList<String>) =
        object : RenderAdjustment() {
            override fun apply() {
                events.add("+$name")
            }

            override fun restore() {
                events.add("-$name")
            }
        }

    private fun expectDrawFailure(draw: () -> Unit) {
        try {
            draw()
            throw AssertionError("Expected draw failure")
        } catch (expected: IllegalStateException) {
            equal("draw failed", expected.message)
        }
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

    private class Probe(
        name: String,
        x: Double,
        y: Double,
        xScale: Double,
        yScale: Double,
        private val localWidth: Double,
        private val localHeight: Double,
        color: Color,
    ) : DrawableElement(name, x, y, xScale, yScale, color) {
        var events: MutableList<String>? = null
        var fail = false

        override val width
            get() = localWidth * xScale

        override val height
            get() = localHeight * yScale

        override fun render(
            left: Double,
            top: Double,
            xScale: Double,
            yScale: Double,
            color: Color,
        ) {
            events?.add(localName)
            if (fail) throw IllegalStateException("draw failed")
        }
    }
}
