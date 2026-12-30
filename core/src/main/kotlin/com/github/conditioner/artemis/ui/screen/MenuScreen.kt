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
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.style.Border
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha

abstract class MenuScreen(private var fadesIn: Boolean = true) : Screen() {
	private val panel =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = PANEL_WIDTH, height = PANEL_HEIGHT)
			style {
				backgroundColor = colorScheme.ground
				border = Border(colorScheme.line)
				borderRadius = Theme.PANEL_RADIUS
			}
		}

	private val enter = Animated(0.0, MotionToken.ENTER, essential = true)
	private val leave = Animated(0.0, MotionToken.EXIT, essential = true)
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
			if (fadesIn) enter.play(0.0, 1.0) else enter.snapTo(1.0)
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

	fun returnTo() {
		fadesIn = false
	}

	private fun animatePanel() {
		val shown = enter.value * (1 - leave.value)
		panel.scale =
			minOf(1.0, (bounds.width - MARGIN) / PANEL_WIDTH, (bounds.height - MARGIN) / PANEL_HEIGHT).coerceAtLeast(0.001)
		panel.opacity = shown
		val scrim = colorScheme.scrim
		style { backgroundColor = scrim.withAlpha((scrim.alpha * shown).toInt()) }
		val then = afterClose ?: return
		if (leave.value < 1.0) return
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
		internal const val HEADER_HEIGHT = 50.0
		internal const val PANE_PADDING = 16.0
		private const val MARGIN = 16.0

		internal fun horizontalLine(x: Double, y: Double, width: Double) = fill(BoundingBox(x, y, width, Theme.STROKE))

		internal fun verticalLine(x: Double, y: Double, height: Double) = fill(BoundingBox(x, y, Theme.STROKE, height))

		private fun fill(box: BoundingBox) =
			Block().configure {
				bounds = box
				style { backgroundColor = colorScheme.line }
			}
	}
}
