package com.github.conditioner.artemis.ui.component

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.ComponentEvent
import com.github.conditioner.artemis.ui.callback.CursorEnter
import com.github.conditioner.artemis.ui.callback.CursorExit
import com.github.conditioner.artemis.ui.callback.Dragged
import com.github.conditioner.artemis.ui.callback.InputCancelled
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Released
import com.github.conditioner.artemis.ui.callback.Scrolled
import com.github.conditioner.artemis.ui.callback.listensFor
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.screen.Screen

class ComponentInput internal constructor(private val screen: Screen) {
	var focused: Component<*>? = null
		private set

	internal var navigatedByKey = false
		private set

	private val heldKeys = mutableSetOf<KeyMapping>()
	private var captured: Component<*>? = null
	private var hovered = emptyList<Component<*>>()
	private var generation = 0L

	private fun attached(component: Component<*>) =
		component.screen === screen && component.effectiveVisible && component.effectiveEnabled

	private fun ancestry(component: Component<*>?) = generateSequence(component) { it.parent }

	internal fun validate() {
		val (kept, lost) = hovered.partition(::attached)
		hovered = kept
		lost.forEach { leave(it) }
		focused?.let { if (!attached(it)) focus(null) }
		captured?.let { if (!attached(it)) cancelCapture() }
	}

	private fun leave(component: Component<*>) {
		component.hovered = false
		component.emit(CursorExit())
	}

	private fun cancelCapture() {
		val component = captured ?: return
		captured = null
		component.pressed = false
		component.emit(InputCancelled())
	}

	fun focus(component: Component<*>?) {
		require(component == null || (attached(component) && component.focusable))
		if (focused === component) return
		focused = component
		ancestry(component?.parent).filterIsInstance<Scroll>().forEach { it.reveal(component!!) }
	}

	private fun hit(component: Component<*>, x: Double, y: Double, clip: Rect?): Component<*>? {
		if (!component.visible || !component.enabled || clip?.contains(x, y) == false) return null
		if (component is ComponentWithChildren<*>) {
			val inner = component.childClip(clip)
			for (child in component.children.asReversed()) hit(child, x, y, inner)?.let { return it }
		}
		return component.takeIf { it.area.contains(x, y) }
	}

	private fun showsPoint(component: Component<*>, x: Double, y: Double) =
		attached(component) &&
			component.area.contains(x, y) &&
			ancestry(component.parent).none { (it as ComponentWithChildren<*>).clipsChildren && !it.area.contains(x, y) }

	fun pointerMove(x: Double, y: Double) {
		val path = ancestry(hit(screen, x, y, null)).toList()
		val started = generation
		val previous = hovered
		hovered = path
		for (component in previous) {
			if (component in path) continue
			if (generation != started) return
			leave(component)
		}
		for (component in path) {
			if (component in previous) continue
			if (generation != started) return
			if (!attached(component) || component !in hovered) continue
			component.hovered = true
			component.emit(CursorEnter())
		}
	}

	fun pointerDown(button: Int, x: Double, y: Double) {
		validate()
		if (button != 0) return
		navigatedByKey = false
		val started = generation
		pointerMove(x, y)
		cancelCapture()
		if (generation != started) return
		val path = ancestry(hit(screen, x, y, null)).toList()
		focus(path.firstOrNull { it.focusable })
		val event = Pressed(x, y, button)
		for (component in path) {
			if (generation != started) return
			component.emit(event)
			if (!event.consumed && !component.listensFor<Clicked>()) continue
			if (generation == started && attached(component)) {
				captured = component
				component.pressed = true
			}
			return
		}
	}

	fun pointerDrag(x: Double, y: Double) {
		validate()
		captured?.emit(Dragged(x, y))
	}

	fun pointerUp(button: Int, x: Double, y: Double) {
		validate()
		if (button != 0) return
		val component = captured ?: return
		val started = generation
		captured = null
		component.pressed = false
		component.emit(Released(x, y, button))
		if (generation == started && showsPoint(component, x, y)) component.emit(Clicked(x, y, button))
	}

	fun scroll(delta: Double, x: Double, y: Double) {
		validate()
		val event = Scrolled(delta)
		ancestry(hit(screen, x, y, null)).firstOrNull { handles(it, event) }
	}

	private fun handles(component: Component<*>, event: ComponentEvent): Boolean {
		component.emit(event)
		return event.consumed
	}

	fun isHeld(key: KeyMapping): Boolean = key in heldKeys

	fun keyReleased(key: KeyMapping?) {
		if (key != null) heldKeys.remove(key)
	}

	fun keyTyped(key: KeyMapping?, character: Char, repeated: Boolean): Boolean {
		if (key != null) heldKeys.add(key)
		validate()
		if (focused?.let { handles(it, KeyPressed(key, character, repeated)) } == true) return true
		if (key != KeyMapping.KEY_TAB || repeated) return false
		val order = focusOrder(screen).toList()
		if (order.isEmpty()) return false
		navigatedByKey = true
		focus(order[(order.indexOf(focused) + 1) % order.size])
		return true
	}

	private fun focusOrder(component: Component<*>): Sequence<Component<*>> =
		sequence {
			if (!component.visible || !component.enabled) return@sequence
			if (component.focusable) yield(component)
			if (component is ComponentWithChildren<*>) component.children.forEach { yieldAll(focusOrder(it)) }
		}

	fun cancel() {
		generation++
		heldKeys.clear()
		cancelCapture()
		focus(null)
		val previous = hovered
		hovered = emptyList()
		previous.forEach(::leave)
	}
}

internal fun ComponentWithChildren<*>.childClip(clip: Rect?): Rect? =
	if (clipsChildren) clip?.intersect(area) ?: area else clip
