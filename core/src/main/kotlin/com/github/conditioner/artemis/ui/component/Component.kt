package com.github.conditioner.artemis.ui.component

import com.github.conditioner.artemis.ui.callback.ComponentEvent
import com.github.conditioner.artemis.ui.callback.ComponentEventBus
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.drawOutline
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.Position
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

data class Size(val width: Double, val height: Double) {
	companion object {
		val ZERO = Size(0.0, 0.0)
	}
}

inline fun <C : Component<*>> C.configure(block: C.() -> Unit): C = apply(block)

abstract class Component<S : ComponentStyles> {
	var parent: ComponentWithChildren<*>? = null
		internal set

	open val screen: Screen?
		get() = parent?.screen

	var bounds = BoundingBox()
	var fillWidth = false
	var fillHeight = false
	var focusable = false
	var offsetX = 0.0
	var offsetY = 0.0

	var scale = 1.0
		set(value) {
			require(value > 0 && value.isFinite())
			field = value
		}

	var opacity = 1.0
		set(value) {
			field = value.coerceIn(0.0, 1.0)
		}

	var visible = true
		set(value) {
			field = value
			screen?.input?.validate()
		}

	var enabled = true
		set(value) {
			field = value
			screen?.input?.validate()
		}

	var hovered = false
		internal set

	var pressed = false
		internal set

	val focused: Boolean
		get() = screen?.input?.focused === this

	val focusVisible: Boolean
		get() = focused && screen?.input?.navigatedByKey == true

	val effectiveVisible: Boolean
		get() = visible && parent?.effectiveVisible != false

	val effectiveEnabled: Boolean
		get() = enabled && parent?.effectiveEnabled != false

	var measuredWidth = 0.0
		internal set

	var measuredHeight = 0.0
		internal set

	internal var layoutX = 0.0
	internal var layoutY = 0.0

	internal val outerWidth: Double
		get() = measuredWidth * scale

	internal val outerHeight: Double
		get() = measuredHeight * scale

	internal val absolute: Boolean
		get() = styles.position == Position.ABSOLUTE

	val worldScale: Double
		get() = (parent?.worldScale ?: 1.0) * scale

	val left: Double
		get() = (parent?.left ?: 0.0) + (layoutX + bounds.x + offsetX) * (parent?.worldScale ?: 1.0)

	val top: Double
		get() = (parent?.top ?: 0.0) + (layoutY + bounds.y + offsetY) * (parent?.worldScale ?: 1.0)

	val right: Double
		get() = left + measuredWidth * worldScale

	val bottom: Double
		get() = top + measuredHeight * worldScale

	internal val area: Rect
		get() = Rect(left, top, right, bottom)

	@Suppress("UNCHECKED_CAST")
	val styles: S by lazy(LazyThreadSafetyMode.NONE) { ComponentStyles() as S }

	fun style(block: S.() -> Unit) = styles.block()

	val events = ComponentEventBus()

	inline fun <reified T : ComponentEvent> on(noinline callback: (T) -> Unit) = events.on(T::class.java, false, callback)

	inline fun <reified T : ComponentEvent> once(noinline callback: (T) -> Unit) = events.on(T::class.java, true, callback)

	fun emit(event: ComponentEvent) = events.emit(event)

	fun fill() {
		fillWidth = true
		fillHeight = true
	}

	protected open fun intrinsicSize(renderer: GuiRenderer): Size = Size.ZERO

	internal fun naturalWidth(renderer: GuiRenderer) = intrinsicSize(renderer).width

	internal open fun measure(renderer: GuiRenderer) {
		val (width, height) = intrinsicSize(renderer)
		measuredWidth = if (bounds.width > 0) bounds.width else width
		measuredHeight = if (bounds.height > 0) bounds.height else height
	}

	internal open fun arrange() {}

	open fun render(renderer: GuiRenderer) {
		styles.backgroundColor?.let { surface(renderer, it) }
	}

	protected fun surface(renderer: GuiRenderer, color: Color, borderColor: Color? = styles.border?.color) {
		val radius = styles.borderRadius * worldScale
		if (borderColor == null) {
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, color)
			return
		}
		val inset = worldScale * (styles.border?.thickness ?: Theme.STROKE)
		renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, borderColor)
		renderer.drawRoundedRectangle(
			left + inset,
			top + inset,
			(right - left - inset * 2).coerceAtLeast(0.0),
			(bottom - top - inset * 2).coerceAtLeast(0.0),
			(radius - inset).coerceAtLeast(0.0),
			color,
		)
	}

	protected fun roundedRectangle(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) = renderer.drawRoundedRectangle(
		left + x * worldScale,
		top + y * worldScale,
		width * worldScale,
		height * worldScale,
		radius * worldScale,
		color,
	)

	protected fun outline(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) = renderer.drawOutline(
		left + x * worldScale,
		top + y * worldScale,
		width * worldScale,
		height * worldScale,
		radius * worldScale,
		Theme.STROKE * worldScale,
		color,
	)

	protected fun focusRing(renderer: GuiRenderer, x: Double, y: Double, width: Double, height: Double, radius: Double) {
		if (!focusVisible) return
		val reach = FOCUS_REACH
		outline(renderer, x - reach, y - reach, width + reach * 2, height + reach * 2, radius + reach, colorScheme.white)
	}

	protected fun textTop(renderer: GuiRenderer, size: Double) = (measuredHeight - renderer.fontHeight * size) / 2

	protected fun rectangle(renderer: GuiRenderer, x: Double, y: Double, width: Double, height: Double, color: Color) =
		renderer.drawRectangle(left + x * worldScale, top + y * worldScale, width * worldScale, height * worldScale, color)

	protected fun text(
		renderer: GuiRenderer,
		text: String,
		x: Double,
		y: Double,
		color: Color = styles.color,
		size: Double = 1.0,
	) = renderer.drawString(text, left + x * worldScale, top + y * worldScale, size * worldScale, size * worldScale, color)

	private companion object {
		const val FOCUS_REACH = 1.5
	}
}
