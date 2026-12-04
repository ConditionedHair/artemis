package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.game.DisplayAccess
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.control.Button
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.util.Maths
import java.awt.Color
import kotlin.math.abs
import kotlin.math.hypot

/** Drag-and-resize editor for enabled HUD modules, with edge alignment guides. */
open class HudEditorScreen(draggableMods: List<HudMod>) : Screen(true) {
    private enum class DragHandle {
        NONE,
        MOVE,
        TOP_RIGHT,
        TOP_LEFT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT;

        val isLeft: Boolean
            get() = this == TOP_LEFT || this == BOTTOM_LEFT

        val isTop: Boolean
            get() = this == TOP_LEFT || this == TOP_RIGHT
    }

    private val mods = ArrayList<HudMod>()
    private var draggedMod: HudMod? = null
    private var dragHandle = DragHandle.NONE
    private var dragStartModX = 0.0
    private var dragStartModY = 0.0
    private var dragStartScale = 0.0
    private var dragStartMouseX = 0.0
    private var dragStartMouseY = 0.0
    private var hoverX = 0.0
    private var hoverY = 0.0
    private var mouseDown = false

    init {
        for (mod in draggableMods) {
            if (mod.settings.getBoolean("enabled")) mods.add(mod)
        }
    }

    override fun renderScreen() {
        if (!mouseDown) {
            hoverX = InputState.mouseX
            hoverY = InputState.mouseY
        }
        for (mod in mods) addModuleOverlay(mod)
        addCatalogButton()
        if (mouseDown && draggedMod != null) updateDraggedModule()
        render()
    }

    private fun addModuleOverlay(mod: HudMod) {
        if (!hasContent(mod)) return
        val settings = mod.settings
        val position = settings.get("position", ScreenPosition::class.java)
        val scale = settings.getDouble("scale")
        val x = position.getAbsoluteX(mod)
        val y = position.getAbsoluteY(mod)
        val width = mod.realWidth * scale
        val height = mod.realHeight * scale
        val overlay = ElementGroup("group", x, y, 1.0, 1.0, Color.WHITE)
        addChild(overlay)
        val bodyHovered = hoverX > x && hoverX < x + width && hoverY > y && hoverY < y + height
        overlay.addChild(
            RectangleElement(
                "rect",
                0.0,
                0.0,
                width,
                height,
                overlayColor(mod, DragHandle.MOVE, bodyHovered),
            )
        )
        addResizeHandle(overlay, mod, DragHandle.TOP_RIGHT, "1", width, 0.0, x, y)
        addResizeHandle(overlay, mod, DragHandle.TOP_LEFT, "2", 0.0, 0.0, x, y)
        addResizeHandle(overlay, mod, DragHandle.BOTTOM_LEFT, "3", 0.0, height, x, y)
        addResizeHandle(overlay, mod, DragHandle.BOTTOM_RIGHT, "4", width, height, x, y)
        overlay.addChild(
            HollowRectangleElement(
                "border",
                0.0,
                0.0,
                width,
                height,
                0.5,
                Color(255, 255, 255, 175),
            )
        )
    }

    private fun addResizeHandle(
        overlay: ElementGroup,
        mod: HudMod,
        handle: DragHandle,
        name: String,
        localX: Double,
        localY: Double,
        moduleX: Double,
        moduleY: Double,
    ) {
        val hovered = nearHandle(moduleX + localX, moduleY + localY, hoverX, hoverY)
        overlay.addChild(
            RectangleElement(
                name,
                localX - HANDLE_RADIUS,
                localY - HANDLE_RADIUS,
                3.0,
                3.0,
                overlayColor(mod, handle, hovered),
            )
        )
    }

    private fun overlayColor(mod: HudMod, handle: DragHandle, hovered: Boolean): Color {
        if (mod == draggedMod && dragHandle == handle) return SELECTED
        return if (hovered) HOVERED else IDLE
    }

    private fun addCatalogButton() {
        val x = DisplayAccess.scaledWidth / 2.0 - 45.0
        val y = DisplayAccess.scaledHeight / 2.0 - 15.0
        val hovered = hoverX >= x && hoverX < x + 90.0 && hoverY >= y && hoverY < y + 30.0
        addChild(
            Button(
                "settings",
                x,
                y,
                1.0,
                1.0,
                Color.WHITE,
                RectangleElement(
                    "rect",
                    0.0,
                    0.0,
                    90.0,
                    30.0,
                    if (hovered) Theme.hover else Theme.background,
                ),
                HollowRectangleElement(
                    "border",
                    0.0,
                    0.0,
                    90.0,
                    30.0,
                    0.5,
                    if (hovered) Theme.text else Theme.disabled,
                ),
                ImageElement(
                    "icon",
                    UiIcon.RESOURCE,
                    10.0,
                    7.0,
                    16.0,
                    16.0,
                    UiIcon.MODULES_GRID.ordinal * UiIcon.CELL_SIZE,
                    0.0,
                    UiIcon.CELL_SIZE,
                    UiIcon.CELL_SIZE,
                    UiIcon.entries.size * UiIcon.CELL_SIZE,
                    UiIcon.CELL_SIZE,
                    Color.WHITE,
                ),
                TextElement(
                    "label",
                    "Modules",
                    34.0,
                    (30.0 - ScreenController.renderer.fontHeight) / 2,
                    1.0,
                    1.0,
                    Theme.text,
                ),
            )
        )
    }

    private fun updateDraggedModule() {
        val mod = draggedMod!!
        if (!hasContent(mod)) {
            cancelDrag()
            return
        }
        val settings = mod.settings
        val savedPosition = settings.get("position", ScreenPosition::class.java)
        val position =
            ScreenPosition(
                savedPosition.getAbsoluteX(mod) / DisplayAccess.scaledWidth,
                savedPosition.getAbsoluteY(mod) / DisplayAccess.scaledHeight,
                ScreenPosition.Anchor.TOP_LEFT,
            )
        val xSnaps = collectSnapEdges(true)
        val ySnaps = collectSnapEdges(false)
        val xGuides = ArrayList<Double>()
        val yGuides = ArrayList<Double>()
        if (dragHandle == DragHandle.MOVE) {
            moveModule(position, settings.getDouble("scale"), xSnaps, ySnaps, xGuides, yGuides)
        } else if (dragHandle != DragHandle.NONE) {
            resizeModule(position, settings, xSnaps, ySnaps, xGuides, yGuides)
        }
        addAlignmentGuides(xGuides, yGuides)
        saveAnchoredPosition(settings, position)
    }

    private fun moveModule(
        position: ScreenPosition,
        scale: Double,
        xSnaps: List<Double>,
        ySnaps: List<Double>,
        xGuides: MutableList<Double>,
        yGuides: MutableList<Double>,
    ) {
        val width = draggedMod!!.realWidth * scale
        val height = draggedMod!!.realHeight * scale
        var x =
            Maths.clampPosition(
                InputState.mouseX - dragStartMouseX + dragStartModX,
                width,
                0.0,
                DisplayAccess.scaledWidth,
            )
        var y =
            Maths.clampPosition(
                InputState.mouseY - dragStartMouseY + dragStartModY,
                height,
                0.0,
                DisplayAccess.scaledHeight,
            )
        x = snapAndRecord(xSnaps, x, xGuides)
        x = snapAndRecord(xSnaps, x + width, xGuides) - width
        y = snapAndRecord(ySnaps, y, yGuides)
        y = snapAndRecord(ySnaps, y + height, yGuides) - height
        position.x = x / DisplayAccess.scaledWidth
        position.y = y / DisplayAccess.scaledHeight
    }

    private fun resizeModule(
        position: ScreenPosition,
        settings: ModSettings,
        xSnaps: List<Double>,
        ySnaps: List<Double>,
        xGuides: MutableList<Double>,
        yGuides: MutableList<Double>,
    ) {
        val oldScale = settings.getDouble("scale")
        val mod = draggedMod!!
        val width = mod.realWidth
        val height = mod.realHeight
        val mouseDelta = InputState.mouseX - dragStartMouseX
        var scale =
            Maths.clamp(
                dragStartScale + (if (dragHandle.isLeft) -mouseDelta else mouseDelta) / width,
                0.5,
                2.0,
            )
        val x = position.getAbsoluteX(mod)
        val y = position.getAbsoluteY(mod)

        // Resize about the opposite corner. Horizontal snapping precedes vertical snapping.
        val movingX = if (dragHandle.isLeft) x - (scale - oldScale) * width else x + width * scale
        val snappedX = nearestSnap(xSnaps, movingX)
        if (xSnaps.contains(snappedX)) {
            scale =
                if (dragHandle.isLeft) oldScale - (snappedX - x) / width else (snappedX - x) / width
            xGuides.add(snappedX)
        }
        val movingY = if (dragHandle.isTop) y - (scale - oldScale) * height else y + height * scale
        val snappedY = nearestSnap(ySnaps, movingY)
        if (ySnaps.contains(snappedY)) {
            scale =
                if (dragHandle.isTop) oldScale - (snappedY - y) / height
                else (snappedY - y) / height
            yGuides.add(snappedY)
        }
        settings["scale"] = scale
        position.adjust(
            if (dragHandle.isLeft) -(scale - oldScale) * width else 0.0,
            if (dragHandle.isTop) -(scale - oldScale) * height else 0.0,
        )
    }

    private fun addAlignmentGuides(xGuides: List<Double>, yGuides: List<Double>) {
        for (x in xGuides) {
            addChild(RectangleElement("xAlign", x, 0.0, 0.5, DisplayAccess.scaledHeight, GUIDE))
        }
        for (y in yGuides) {
            addChild(RectangleElement("yAlign", 0.0, y, DisplayAccess.scaledWidth, 0.5, GUIDE))
        }
    }

    private fun saveAnchoredPosition(settings: ModSettings, position: ScreenPosition) {
        val mod = draggedMod!!
        val relativeCenterX =
            (position.getAbsoluteX(mod) + mod.realWidth / 2.0) / DisplayAccess.scaledWidth
        val relativeCenterY =
            (position.getAbsoluteY(mod) + mod.realHeight / 2.0) / DisplayAccess.scaledHeight
        val anchor =
            ScreenPosition.Anchor.getAnchor(
                anchorCoordinate(relativeCenterX),
                anchorCoordinate(relativeCenterY),
            )
        settings["position"] = position.updateAnchor(anchor!!, mod)
    }

    private fun snapAndRecord(
        edges: List<Double>,
        coordinate: Double,
        guides: MutableList<Double>,
    ): Double {
        val snapped = nearestSnap(edges, coordinate)
        if (edges.contains(snapped)) guides.add(snapped)
        return snapped
    }

    private fun collectSnapEdges(horizontal: Boolean): List<Double> {
        val edges = ArrayList<Double>()
        for (mod in mods) {
            if (mod != draggedMod && hasContent(mod)) {
                val position = mod.settings.get("position", ScreenPosition::class.java)
                val start =
                    if (horizontal) position.getAbsoluteX(mod) else position.getAbsoluteY(mod)
                val size = if (horizontal) mod.realWidth else mod.realHeight
                edges.add(start)
                edges.add(start + size * mod.settings.getDouble("scale"))
            }
        }
        return edges
    }

    override fun exit() {
        for (mod in mods) ModRegistry.findRegistration(mod)?.let(ModSettingsStore::saveSettings)
    }

    override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
        if (key == InputCodes.KeyMapping.KEY_ESCAPE) ScreenController.close(this)
    }

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        for (mod in mods) {
            if (!hasContent(mod)) continue
            val settings = mod.settings
            val position = settings.get("position", ScreenPosition::class.java)
            val x = position.getAbsoluteX(mod)
            val y = position.getAbsoluteY(mod)
            val scale = settings.getDouble("scale")
            val handle =
                hitTest(
                    mouseX,
                    mouseY,
                    x,
                    y,
                    mod.realWidth * scale,
                    mod.realHeight * scale,
                )
            if (handle != DragHandle.NONE) {
                dragHandle = handle
                dragStartScale = scale
                dragStartModX = x
                dragStartModY = y
                draggedMod = mod
                dragStartMouseX = mouseX
                dragStartMouseY = mouseY
            }
        }
        mouseDown = true
        super.mouseClicked(button, mouseX, mouseY)
    }

    override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
        // Drag position is sampled once per rendered frame.
    }

    override fun mouseReleased(button: Int, mouseX: Double, mouseY: Double) {
        cancelDrag()
    }

    private fun cancelDrag() {
        draggedMod = null
        dragHandle = DragHandle.NONE
        mouseDown = false
    }

    override fun buttonPressed(name: String) {
        if (name == "settings") {
            ScreenController.close(this)
            ScreenController.show(
                ModCatalogScreen(ModRegistry.findLoadedMods(ConfigurableMod::class.java), false)
            )
        }
    }

    companion object {
        private const val SNAP_DISTANCE = 2.0
        private const val HANDLE_RADIUS = 1.5
        private val SELECTED = Color(255, 255, 255, 145)
        private val HOVERED = Color(255, 255, 255, 110)
        private val IDLE = Color(255, 255, 255, 75)
        private val GUIDE = Color(255, 255, 255, 150)

        internal fun hasContent(mod: HudMod): Boolean {
            val width = mod.width
            val height = mod.height
            return width.isFinite() && height.isFinite() && width > 0.0 && height > 0.0
        }

        @JvmStatic
        fun anchorCoordinate(relativeCenter: Double): Double =
            if (relativeCenter > 0.33333334f.toDouble()) {
                if (relativeCenter > 0.6666667f.toDouble()) 1.0 else 0.5
            } else {
                0.0
            }

        @JvmStatic
        fun nearestSnap(edges: List<Double>, coordinate: Double): Double {
            // Keep the existing tie ordering while selecting only nearby edges.
            val distances = HashMap<Double, Double>()
            for (edge in edges) {
                val distance = abs(edge - coordinate)
                if (distance < SNAP_DISTANCE) distances[edge] = distance
            }
            var result = coordinate
            var shortestDistance = Double.POSITIVE_INFINITY
            for ((edge, distance) in distances) {
                if (distance < shortestDistance) {
                    result = edge
                    shortestDistance = distance
                }
            }
            return result
        }

        @JvmStatic
        private fun hitTest(
            mouseX: Double,
            mouseY: Double,
            x: Double,
            y: Double,
            width: Double,
            height: Double,
        ): DragHandle {
            if (nearHandle(x + width, y + height, mouseX, mouseY)) return DragHandle.BOTTOM_RIGHT
            if (nearHandle(x + width, y, mouseX, mouseY)) return DragHandle.TOP_RIGHT
            if (nearHandle(x, y, mouseX, mouseY)) return DragHandle.TOP_LEFT
            if (nearHandle(x, y + height, mouseX, mouseY)) return DragHandle.BOTTOM_LEFT
            return if (mouseX > x && mouseX < x + width && mouseY > y && mouseY < y + height) {
                DragHandle.MOVE
            } else {
                DragHandle.NONE
            }
        }

        @JvmStatic
        private fun nearHandle(x: Double, y: Double, mouseX: Double, mouseY: Double): Boolean =
            hypot(mouseX - x, mouseY - y) < HANDLE_RADIUS
    }
}
