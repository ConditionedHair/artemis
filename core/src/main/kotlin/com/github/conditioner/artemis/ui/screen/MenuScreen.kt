package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Container
import com.github.conditioner.artemis.ui.retained.Glyph
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

/**
 * Shared branded menu frame. The panel scales to fit the viewport; drawing and input use the same
 * transform. Entrances and the exit follow the Motion tokens and jump when motion is reduced.
 */
abstract class MenuScreen(private var entrance: Entrance) : RetainedScreen() {
	/** How the panel arrives: opening fades and scales in, navigation slides. */
	enum class Entrance {
		OPEN,
		PUSH,
		POP,
	}

	/** `skipAnimation` screens arrive by navigation, sliding in rather than opening. */
	constructor(skipAnimation: Boolean) : this(if (skipAnimation) Entrance.PUSH else Entrance.OPEN)

	protected val panel =
		Box().apply {
			width = PANEL_WIDTH
			height = PANEL_HEIGHT
			background = Theme.background
			borderColor = Theme.border
			cornerRadius = Theme.PANEL_RADIUS
		}

	private val enter = Animated(0.0, MotionToken.ENTER)
	private val leave = Animated(0.0, MotionToken.EXIT)
	private var afterClose: (() -> Unit)? = null

	protected open fun closeMenu() = animateClose {}

	/** Plays the exit, then closes and runs [then]. Repeated requests are ignored. */
	protected fun animateClose(then: () -> Unit) {
		if (afterClose != null) return
		afterClose = then
		leave.animateTo(1.0)
	}

	/** Replays an entrance the next time this already-built screen is shown. */
	fun arriveBy(next: Entrance) {
		entrance = next
	}

	override fun init() {
		afterClose = null
		leave.snapTo(0.0)
		enter.play(0.0, 1.0, if (entrance == Entrance.OPEN) MotionToken.ENTER else MotionToken.STANDARD)
		onEntrance()
	}

	/** Restart child entrances, such as staggered cards. */
	protected open fun onEntrance() {}

	final override fun buildContent() {
		root.add(panel)
		buildMenu()
	}

	protected abstract fun buildMenu()

	final override fun updateContent(width: Double, height: Double) {
		val shown = enter.value
		val gone = leave.value
		val fit =
			minOf(1.0, (width - 16.0) / PANEL_WIDTH, (height - 16.0) / PANEL_HEIGHT)
				.coerceAtLeast(0.001)
		val open = entrance == Entrance.OPEN
		val scale = fit * (if (open) 0.97 + 0.03 * shown else 1.0) * (1 - 0.02 * gone)
		panel.scaleX = scale
		panel.scaleY = scale
		panel.x = (width - PANEL_WIDTH * scale) / 2.0
		panel.y = (height - PANEL_HEIGHT * scale) / 2.0
		panel.offsetX =
			when (entrance) {
				Entrance.PUSH -> 14.0 * (1 - shown)
				Entrance.POP -> -14.0 * (1 - shown)
				Entrance.OPEN -> 0.0
			} * fit
		panel.offsetY = if (open) 5.0 * fit * (1 - shown) else 0.0
		panel.opacity = shown.coerceIn(0.0, 1.0) * (1 - gone)
		val dim = (if (open) shown.coerceIn(0.0, 1.0) else 1.0) * (1 - gone)
		root.background = Color(Theme.overlay.red, Theme.overlay.green, Theme.overlay.blue, (Theme.overlay.alpha * dim).toInt())
		val then = afterClose
		if (then != null && (gone >= 1.0 || Motion.reduced)) {
			afterClose = null
			ScreenController.close(this)
			then()
		}
		updateMenu()
	}

	protected open fun updateMenu() {}

	override fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		if (!scene.keyTyped(key, character, repeatEvent) && key == KeyMapping.KEY_ESCAPE) closeMenu()
	}

	/** A square icon button with a vector glyph. */
	protected fun Container.glyphButton(shape: GlyphShape, size: Double = 22.0, onClick: () -> Unit): Button =
		add(
			Button(onClick = onClick).apply {
				width = size
				height = size
				padding = 0.0
				add(
					Glyph(shape, size * 0.5).apply {
						x = size * 0.25
						y = size * 0.25
						color = Theme.text
					}
				)
			}
		)

	companion object {
		const val PANEL_WIDTH = 520.0
		const val PANEL_HEIGHT = 330.0
	}
}
