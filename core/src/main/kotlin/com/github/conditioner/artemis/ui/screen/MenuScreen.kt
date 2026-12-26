package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.layout.Align
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.style.Border
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha

abstract class MenuScreen(private var entrance: Entrance) : Screen() {
	enum class Entrance {
		OPEN,
		PUSH,
		POP,
	}

	constructor(skipAnimation: Boolean) : this(if (skipAnimation) Entrance.PUSH else Entrance.OPEN)

	private val panel =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = PANEL_WIDTH, height = PANEL_HEIGHT)
			style {
				backgroundColor = colorScheme.background
				border = Border(colorScheme.border)
				borderRadius = Theme.PANEL_RADIUS
			}
		}

	private val enter = Animated(0.0, MotionToken.ENTER)
	private val leave = Animated(0.0, MotionToken.EXIT)
	private var afterClose: (() -> Unit)? = null

	override val usesMenuFont = true

	init {
		layout {
			align = Align.CENTER
			justify = Justify.CENTER
		}
		on<Opened> {
			afterClose = null
			leave.snapTo(0.0)
			enter.play(0.0, 1.0, if (entrance == Entrance.OPEN) MotionToken.ENTER else MotionToken.STANDARD)
		}
		on<Updated> { animatePanel() }
	}

	protected abstract fun content(): List<Component<*>>

	final override fun init() {
		panel.children(content())
		children(panel)
	}

	protected open fun closeMenu() = animateClose {}

	protected fun animateClose(then: () -> Unit) {
		if (afterClose != null) return
		cancelInteraction()
		afterClose = then
		leave.animateTo(1.0)
	}

	fun arriveBy(next: Entrance) {
		entrance = next
	}

	private fun animatePanel() {
		val shown = enter.value
		val gone = leave.value
		val fit =
			minOf(1.0, (bounds.width - MARGIN) / PANEL_WIDTH, (bounds.height - MARGIN) / PANEL_HEIGHT).coerceAtLeast(0.001)
		val opening = entrance == Entrance.OPEN
		panel.scale = fit * (if (opening) 0.97 + 0.03 * shown else 1.0) * (1 - 0.02 * gone)
		panel.offsetX =
			when (entrance) {
				Entrance.PUSH -> 14.0 * (1 - shown)
				Entrance.POP -> -14.0 * (1 - shown)
				else -> 0.0
			} * fit
		panel.offsetY = if (opening) 5.0 * fit * (1 - shown) else 0.0
		panel.opacity = shown.coerceIn(0.0, 1.0) * (1 - gone)
		val dim = (if (opening) shown.coerceIn(0.0, 1.0) else 1.0) * (1 - gone)
		val overlay = colorScheme.overlay
		style { backgroundColor = overlay.withAlpha((overlay.alpha * dim).toInt()) }
		val then = afterClose ?: return
		if (gone < 1.0 && !Motion.reduced) return
		afterClose = null
		ScreenController.close(this)
		then()
	}

	override fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		if (!input.keyTyped(key, character, repeatEvent) && key == KeyMapping.KEY_ESCAPE) closeMenu()
	}

	companion object {
		const val PANEL_WIDTH = 520.0
		const val PANEL_HEIGHT = 330.0
		private const val MARGIN = 16.0
	}
}
