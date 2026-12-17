package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color

internal data class Rect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
	fun contains(x: Double, y: Double) = x >= left && y >= top && x < right && y < bottom

	fun intersect(other: Rect) =
		Rect(
			maxOf(left, other.left),
			maxOf(top, other.top),
			minOf(right, other.right),
			minOf(bottom, other.bottom),
		)
}

@DslMarker annotation class UiDsl

/** Retained geometry. Zero width/height means intrinsic size; coordinates are parent-local. */
@UiDsl
open class Element {
	var parent: Container? = null
		internal set

	var x = 0.0
	var y = 0.0
	var width = 0.0
	var height = 0.0
	var scaleX = 1.0
		set(value) {
			require(value > 0 && value.isFinite())
			field = value
		}

	var scaleY = 1.0
		set(value) {
			require(value > 0 && value.isFinite())
			field = value
		}

	var visible = true
		set(value) {
			field = value
			scene?.validateInput()
		}

	var enabled = true
		set(value) {
			field = value
			scene?.validateInput()
		}

	/** Visual-only offset for motion; layout and siblings ignore it, hit-testing follows it. */
	var offsetX = 0.0
	var offsetY = 0.0

	/** Multiplies this subtree's colours while painting. */
	var opacity = 1.0
		set(value) {
			field = value.coerceIn(0.0, 1.0)
		}

	var absolute = false
	var fillWidth = false
	var fillHeight = false
	var focusable = false
	var hovered = false
		internal set

	var onHoverChanged: (Boolean) -> Unit = {}
	var background: Color? = null
	var borderColor: Color? = null
	var cornerRadius = 0.0
	var onUpdate: (() -> Unit)? = null
	var measuredWidth = 0.0
		internal set

	var measuredHeight = 0.0
		internal set

	internal var layoutX = 0.0
	internal var layoutY = 0.0
	internal var ownerScene: Scene? = null
	internal val scene: Scene?
		get() = ownerScene ?: parent?.scene

	val effectiveVisible: Boolean
		get() = visible && (parent?.effectiveVisible != false)

	val effectiveEnabled: Boolean
		get() = enabled && (parent?.effectiveEnabled != false)

	val focused: Boolean
		get() = scene?.focused === this

	val worldScaleX: Double
		get() = (parent?.worldScaleX ?: 1.0) * scaleX

	val worldScaleY: Double
		get() = (parent?.worldScaleY ?: 1.0) * scaleY

	val left: Double
		get() = (parent?.left ?: 0.0) + (layoutX + x + offsetX) * (parent?.worldScaleX ?: 1.0)

	val top: Double
		get() = (parent?.top ?: 0.0) + (layoutY + y + offsetY) * (parent?.worldScaleY ?: 1.0)

	val right: Double
		get() = left + measuredWidth * worldScaleX

	val bottom: Double
		get() = top + measuredHeight * worldScaleY

	internal val bounds
		get() = Rect(left, top, right, bottom)

	protected open fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> = 0.0 to 0.0

	internal open fun measure(renderer: GuiRenderer) {
		val (w, h) = intrinsicSize(renderer)
		measuredWidth = if (width > 0) width else w
		measuredHeight = if (height > 0) height else h
	}

	internal open fun arrange() {}

	open fun draw(renderer: GuiRenderer) {
		background?.let { surface(renderer, it) }
	}

	protected fun surface(renderer: GuiRenderer, color: Color) {
		val radius = cornerRadius * minOf(worldScaleX, worldScaleY)
		val border = borderColor
		if (border != null) {
			val inset = minOf(worldScaleX, worldScaleY) * Theme.STROKE
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, border)
			renderer.drawRoundedRectangle(
				left + inset, top + inset,
				(right - left - inset * 2).coerceAtLeast(0.0),
				(bottom - top - inset * 2).coerceAtLeast(0.0),
				(radius - inset).coerceAtLeast(0.0), color,
			)
		} else {
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, color)
		}
	}

	protected fun roundedRectangle(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) {
		renderer.drawRoundedRectangle(
			left + x * worldScaleX,
			top + y * worldScaleY,
			width * worldScaleX,
			height * worldScaleY,
			radius * minOf(worldScaleX, worldScaleY),
			color,
		)
	}

	protected fun rectangle(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		color: Color,
	) {
		renderer.drawRectangle(
			left + x * worldScaleX,
			top + y * worldScaleY,
			width * worldScaleX,
			height * worldScaleY,
			color,
		)
	}

	protected fun label(
		renderer: GuiRenderer,
		text: String,
		x: Double,
		y: Double,
		color: Color = Theme.text,
	) {
		renderer.drawString(
			text,
			left + x * worldScaleX,
			top + y * worldScaleY,
			worldScaleX,
			worldScaleY,
			color,
		)
	}

	open fun pointerDown(button: Int, x: Double, y: Double): Boolean = false

	open fun pointerDrag(x: Double, y: Double) {}

	open fun pointerUp(button: Int, x: Double, y: Double) {}

	open fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean = false

	open fun scroll(delta: Double): Boolean = false

	open fun cancelInput() {}

	open fun focusChanged(focused: Boolean) {}
}

/** Nocturne design tokens shared by menus and editor chrome (see the Artemis UI redesign canvas). */
object Theme {
	const val PANEL_RADIUS = 10.0
	const val CONTROL_RADIUS = 5.0
	const val CARD_RADIUS = 7.0
	const val STROKE = 0.5
	const val INSET = 20.0
	const val GAP = 8.0

	// Palette
	val ink = Color(0x0e0e12)
	val surface = Color(0x15151b)
	val raised = Color(0x1c1c24)
	val line = Color(0x2a2a34)
	val text = Color(0xedebf5)
	val muted = Color(0x9a97a8)
	val moonlight = Color(0xb9a8ff)
	val violet = Color(0x7b61ff)
	val moon = Color(0xff7ac6)

	// Roles
	val background = Color(0x121217)
	val control = raised
	val hover = Color(0x24232e)
	val border = line
	val accent = moonlight
	val accentInk = Color(0x17132b)
	val selected = Color(0x1e1c2b)
	val cardOn = Color(0x1a1826)
	val cardOnBorder = Color(0x463e72)
	val disabled = Color(0x34333f)
	val danger = Color(0xff8a8a)
	val guide = Color(0xff8ad8)
	val overlay = Color(8, 8, 12, 150)
}

open class Container : Element() {
	private val elements = mutableListOf<Element>()
	val children: List<Element>
		get() = elements.toList()

	var padding = 0.0
	var gap = 6.0
	var clipChildren = false
	internal open val clipsChildren: Boolean
		get() = clipChildren

	fun <T : Element> add(element: T): T {
		check(scene?.rendering != true) { "Cannot mutate the tree while rendering" }
		require(element.parent == null && element.ownerScene == null) {
			"Element already has an owner"
		}
		var ancestor: Element? = this
		while (ancestor != null) {
			require(ancestor !== element) { "Container cycle" }
			ancestor = ancestor.parent
		}
		elements.add(element)
		element.parent = this
		return element
	}

	fun remove(element: Element): Boolean {
		check(scene?.rendering != true) { "Cannot mutate the tree while rendering" }
		val owner = scene
		if (!elements.remove(element)) return false
		element.parent = null
		owner?.validateInput()
		return true
	}

	fun clear() {
		children.forEach(::remove)
	}

	override fun measure(renderer: GuiRenderer) {
		children.filter { it.visible }.forEach { it.measure(renderer) }
		super.measure(renderer)
	}

	override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
		val items = children.filter { it.visible }
		return (items.maxOfOrNull { it.x + it.measuredWidth * it.scaleX } ?: 0.0) + padding * 2 to
			(items.maxOfOrNull { it.y + it.measuredHeight * it.scaleY } ?: 0.0) + padding * 2
	}

	override fun arrange() {
		children
			.filter { it.visible }
			.forEach { child ->
				place(
					child,
					padding,
					padding,
					measuredWidth - padding * 2,
					measuredHeight - padding * 2,
				)
			}
	}

	internal fun place(child: Element, x: Double, y: Double, width: Double, height: Double) {
		child.layoutX = if (child.absolute) 0.0 else x
		child.layoutY = if (child.absolute) 0.0 else y
		if (child.fillWidth) child.measuredWidth = maxOf(0.0, width) / child.scaleX
		if (child.fillHeight) child.measuredHeight = maxOf(0.0, height) / child.scaleY
		child.arrange()
	}
}
