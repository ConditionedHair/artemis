package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.render.GuiRenderer

/** Owns layout, clipping, focus and a single primary-pointer capture. */
class Scene(val root: Container) {
    var focused: Element? = null
        private set

    private var captured: Element? = null
    private var inputGeneration = 0L
    private var hovered = emptyList<Element>()

    /** Hover follows the frontmost hit path, including ancestors of composed content. */
    fun pointerMove(x: Double, y: Double) {
        val path = mutableListOf<Element>()
        var target = hit(root, x, y, null)
        while (target != null) {
            path.add(target)
            target = target.parent
        }
        val generation = inputGeneration
        val previous = hovered
        hovered = path
        for (element in previous.filterNot { it in path }) {
            if (generation != inputGeneration) return
            element.hovered = false
            element.onHoverChanged(false)
        }
        for (element in path.filterNot { it in previous }) {
            if (generation != inputGeneration) return
            if (!attached(element) || element !in hovered) continue
            element.hovered = true
            element.onHoverChanged(true)
        }
    }

    internal var rendering = false
        private set

    init {
        require(root.parent == null && root.ownerScene == null)
        root.ownerScene = this
    }

    private fun attached(element: Element) =
        element.scene === this && element.effectiveVisible && element.effectiveEnabled

    internal fun validateInput() {
        val invalidHover = hovered.filterNot(::attached)
        hovered = hovered.filter(::attached)
        invalidHover.forEach {
            it.hovered = false
            it.onHoverChanged(false)
        }
        focused?.let { if (!attached(it)) focus(null) }
        captured?.let {
            if (!attached(it)) {
                captured = null
                it.cancelInput()
            }
        }
    }

    fun focus(element: Element?) {
        require(element == null || (attached(element) && element.focusable))
        if (focused === element) return
        val old = focused
        focused = element
        old?.focusChanged(false)
        if (focused !== element) return
        element?.focusChanged(true)
        if (element != null && focused === element) {
            var ancestor = element.parent
            while (ancestor != null) {
                if (ancestor is Scroll) ancestor.reveal(element)
                ancestor = ancestor.parent
            }
        }
    }

    private fun update(element: Element) {
        element.onUpdate?.invoke()
        if (element is Container) element.children.forEach { update(it) }
    }

    fun render(renderer: GuiRenderer) {
        check(!rendering)
        update(root)
        validateInput()
        rendering = true
        try {
            root.measure(renderer)
            root.layoutX = 0.0
            root.layoutY = 0.0
            root.arrange()
            paint(renderer, root, null)
        } finally {
            rendering = false
            renderer.disableScissor()
        }
    }

    private fun applyClip(renderer: GuiRenderer, clip: Rect?) {
        if (clip == null) renderer.disableScissor()
        else
            renderer.enableScissor(
                clip.left,
                clip.top,
                maxOf(0.0, clip.right - clip.left),
                maxOf(0.0, clip.bottom - clip.top),
            )
    }

    private fun paint(renderer: GuiRenderer, element: Element, clip: Rect?) {
        if (!element.visible) return
        applyClip(renderer, clip)
        element.draw(renderer)
        if (element is Container) {
            val childClip =
                if (element.clipsChildren) clip?.intersect(element.bounds) ?: element.bounds
                else clip
            element.children.forEach { paint(renderer, it, childClip) }
        }
        applyClip(renderer, clip)
    }

    private fun hit(element: Element, x: Double, y: Double, clip: Rect?): Element? {
        if (!element.visible || !element.enabled || clip?.contains(x, y) == false) return null
        if (element is Container) {
            val childClip =
                if (element.clipsChildren) clip?.intersect(element.bounds) ?: element.bounds
                else clip
            for (child in element.children.asReversed()) hit(child, x, y, childClip)?.let {
                return it
            }
        }
        return element.takeIf { it.bounds.contains(x, y) }
    }

    internal fun containsVisiblePoint(element: Element, x: Double, y: Double): Boolean {
        if (!attached(element) || !element.bounds.contains(x, y)) return false
        var ancestor = element.parent
        while (ancestor != null) {
            if (ancestor.clipsChildren && !ancestor.bounds.contains(x, y)) return false
            ancestor = ancestor.parent
        }
        return true
    }

    fun pointerDown(button: Int, x: Double, y: Double): Boolean {
        validateInput()
        if (button != 0) return false
        val generation = inputGeneration
        pointerMove(x, y)
        captured?.cancelInput()
        captured = null
        if (generation != inputGeneration) return false
        var target = hit(root, x, y, null)
        var focusTarget = target
        while (focusTarget != null && !focusTarget.focusable) focusTarget = focusTarget.parent
        focus(focusTarget)
        while (target != null && generation == inputGeneration) {
            if (target.pointerDown(button, x, y)) {
                if (generation == inputGeneration && attached(target)) captured = target
                return true
            }
            target = target.parent
        }
        return false
    }

    fun pointerDrag(button: Int, x: Double, y: Double): Boolean = button == 0 && pointerDrag(x, y)

    fun pointerDrag(x: Double, y: Double): Boolean {
        validateInput()
        val target = captured ?: return false
        target.pointerDrag(x, y)
        return true
    }

    fun pointerUp(button: Int, x: Double, y: Double): Boolean {
        validateInput()
        if (button != 0) return false
        val target = captured ?: return false
        captured = null
        target.pointerUp(button, x, y)
        return true
    }

    fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean = false): Boolean {
        validateInput()
        if (focused?.keyTyped(key, char, repeat) == true) return true
        if (key != KeyMapping.KEY_TAB || repeat) return false
        val order = mutableListOf<Element>()
        fun collect(element: Element) {
            if (!element.effectiveVisible || !element.effectiveEnabled) return
            if (element.focusable) order.add(element)
            if (element is Container) element.children.forEach(::collect)
        }
        collect(root)
        if (order.isEmpty()) return false
        focus(order[(order.indexOf(focused) + 1) % order.size])
        return true
    }

    /** Positive delta scrolls upward. Normalize raw wheel ticks in the platform adapter. */
    fun scroll(delta: Double, x: Double, y: Double): Boolean {
        validateInput()
        var target = hit(root, x, y, null)
        while (target != null) {
            if (target.scroll(delta)) return true
            target = target.parent
        }
        return false
    }

    fun cancelInput() {
        inputGeneration++
        val target = captured
        captured = null
        target?.cancelInput()
        focus(null)
        val previous = hovered
        hovered = emptyList()
        previous.forEach {
            it.hovered = false
            it.onHoverChanged(false)
        }
    }
}
