package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.ArtemisMark
import com.github.conditioner.artemis.ui.retained.Scroll
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme

/** Shared branded menu frame. Drawing and input use the same viewport transform. */
abstract class MenuScreen(private val skipAnimation: Boolean) : RetainedScreen() {
	protected val panel =
		Box().apply {
			width = PANEL_WIDTH
			height = PANEL_HEIGHT
			background = Theme.background
			borderColor = Theme.border
			cornerRadius = Theme.PANEL_RADIUS
		}
	protected val content =
		Scroll().apply {
			x = Theme.INSET
			y = 98.0
			width = PANEL_WIDTH - Theme.INSET * 2 - 6.0
			height = PANEL_HEIGHT - y - 32.0
		}
	private var openedAt = 0L
	protected abstract val title: String
	protected open val subtitle = "Configure your experience"
	protected open val closeLabel = "Close"

	protected open fun closeMenu() = ScreenController.close(this)

	final override fun buildContent() {
		openedAt = System.nanoTime()
		root.background = Theme.overlay
		root.add(panel)
		panel.add(ArtemisMark().apply { x = Theme.INSET; y = 15.0 })
		panel.add(
			Text("artemis").apply {
				x = 42.0
				y = 19.0
				scale = .9
				color = Theme.muted
			}
		)
		panel.add(
			Text(title).apply {
				x = Theme.INSET
				y = 43.0
				scale = minOf(1.5, (PANEL_WIDTH - Theme.INSET * 2) / maxOf(1, ScreenController.renderer.getStringWidth(text)))
			}
		)
		panel.add(
			Text(subtitle).apply {
				x = Theme.INSET
				y = 68.0
				color = Theme.muted
				scale = .8
			}
		)
		panel.add(
			Button(closeLabel) { closeMenu() }
				.apply {
					x = PANEL_WIDTH - Theme.INSET - 62.0
					y = 16.0
					width = 62.0
					height = 24.0
				}
		)
		panel.add(
			Box().apply {
				x = Theme.INSET
				y = 87.0
				width = PANEL_WIDTH - Theme.INSET * 2
				height = Theme.STROKE
				background = Theme.border
			}
		)
		panel.add(
			Text("Changes apply immediately").apply {
				x = Theme.INSET
				y = PANEL_HEIGHT - 18.0
				scale = .75
				color = Theme.muted
			}
		)
		panel.add(
			Text("Esc to close").apply {
				x = PANEL_WIDTH - Theme.INSET - ScreenController.renderer.getStringWidth(text) * .75
				y = PANEL_HEIGHT - 18.0
				scale = .75
				color = Theme.muted
			}
		)
		buildMenu()
		panel.add(content)
	}

	protected abstract fun buildMenu()

	final override fun updateContent(width: Double, height: Double) {
		val progress =
			if (skipAnimation) 1.0
			else ((System.nanoTime() - openedAt) / 150_000_000.0).coerceIn(0.0, 1.0)
		val eased = progress * progress * (3 - 2 * progress)
		val fit =
			minOf(1.0, (width - 16.0) / PANEL_WIDTH, (height - 16.0) / PANEL_HEIGHT)
				.coerceAtLeast(0.001)
		panel.scaleX = fit
		panel.scaleY = fit
		panel.x = (width - PANEL_WIDTH * fit) / 2.0
		panel.y = (height - PANEL_HEIGHT * fit) / 2.0 + 6.0 * fit * (1 - eased)
	}

	companion object {
		const val PANEL_WIDTH = 480.0
		const val PANEL_HEIGHT = 340.0
	}
}
