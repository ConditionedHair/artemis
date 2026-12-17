package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Glyphs
import com.github.conditioner.artemis.ui.retained.Icon
import com.github.conditioner.artemis.ui.retained.Paragraph
import com.github.conditioner.artemis.ui.retained.Scroll
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.retainedView
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

/**
 * Pushes declared settings into a legacy control's ordered values on first load, then writes the
 * control's values back. Only external declarations using the compatibility bridge need this.
 */
internal fun applySettingValues(
	mod: ConfigurableMod,
	controls: Iterable<SettingControl>,
	firstLoad: Boolean,
) {
	for (control in controls) {
		if (firstLoad) {
			control.values = control.settingKeys.map { mod.settings.values[it] }.toTypedArray()
		} else {
			val values = control.values
			control.settingKeys.forEachIndexed { index, key -> mod.settings.values[key] = values[index] }
		}
	}
}

/**
 * Settings views are created once; built-in controls write settings directly on change. HUD
 * modules get a live preview pane beside their rows.
 */
open class ModSettingsScreen(
	private val mod: ConfigurableMod,
	skipAnimation: Boolean,
	private val onBack: (() -> Unit)? = null,
) : MenuScreen(skipAnimation) {
	override fun closeMenu() = animateClose { onBack?.invoke() }

	private val sections =
		buildList {
			// Every HUD shares the lock toggle, so it is added here rather than per mod.
			if (mod is HudMod) add(SettingsGroup(8.0, BooleanSettingControl("Locked", mod.locked)))
			addAll(mod.settingsSections)
		}
	// Only legacy external sections use first-load array synchronisation.
	private var firstLoad = true
	private val rows = mutableListOf<Pair<Element, Animated>>()
	private var started = false

	override fun buildMenu() {
		buildHeader()
		val preview = mod as? HudMod
		val scroll =
			panel.add(
				Scroll().apply {
					x = 14.0
					y = HEADER + 8.0
					width = PANEL_WIDTH - 28.0 - 6.0 - if (preview != null) PREVIEW_WIDTH else 0.0
					height = PANEL_HEIGHT - y - 10.0
				}
			)
		val column =
			scroll.add(
				Column().apply {
					width = scroll.width
					gap = SEPARATION
				}
			)
		for (section in sections) {
			val view = section.retainedView(mod, scroll.width)
			if (view is LegacySectionView) {
				view.synchronise = { synchroniseControls(section) }
			}
			val appear = Animated(1.0, MotionToken.ENTER)
			view.onUpdate.let { previous ->
				view.onUpdate = {
					previous?.invoke()
					view.opacity = appear.value.coerceIn(0.0, 1.0)
					view.offsetY = 3.0 * (1 - appear.value)
				}
			}
			rows.add(view to appear)
			column.add(view)
		}
		if (preview != null) buildPreview(preview)
	}

	private fun buildHeader() {
		panel.add(
			BackButton(if (onBack != null) "Back" else "Close") { closeMenu() }
				.apply {
					x = 14.0
					y = 12.0
					width = 58.0
					height = 22.0
				}
		)
		panel.add(
			Box().apply {
				x = 80.0
				y = 12.0
				width = 22.0
				height = 22.0
				cornerRadius = 6.0
				background = Theme.violet
				add(Icon(UiIcon.forModule(mod.id)).apply { x = 4.0; y = 4.0; width = 14.0; height = 14.0 })
			}
		)
		panel.add(
			Text(mod.displayName).apply {
				x = 110.0
				y = 11.0
				scale = 1.25
				width = (PANEL_WIDTH - 110.0 - 80.0) / scale
			}
		)
		panel.add(
			Text(mod.description.ifEmpty { "Module settings" }).apply {
				x = 110.0
				y = 27.0
				scale = 0.7
				color = Theme.muted
				width = (PANEL_WIDTH - 110.0 - 80.0) / scale
			}
		)
		panel.add(
			Button("Reset") { reset() }
				.apply {
					x = PANEL_WIDTH - 14.0 - 52.0
					y = 12.0
					width = 52.0
					height = 22.0
				}
		)
		panel.add(
			Box().apply {
				y = HEADER
				width = PANEL_WIDTH
				height = Theme.STROKE
				background = Theme.border
			}
		)
	}

	private fun buildPreview(hud: HudMod) {
		val paneX = PANEL_WIDTH - PREVIEW_WIDTH
		panel.add(
			Box().apply {
				x = paneX
				y = HEADER + Theme.STROKE
				width = PREVIEW_WIDTH - Theme.STROKE
				height = PANEL_HEIGHT - HEADER - Theme.STROKE * 2
				background = Theme.ink
				cornerRadius = Theme.PANEL_RADIUS
			}
		)
		// Square the pane's top-left and left edge against the divider.
		panel.add(
			Box().apply {
				x = paneX
				y = HEADER + Theme.STROKE
				width = 12.0
				height = PANEL_HEIGHT - HEADER - Theme.STROKE * 2
				background = Theme.ink
			}
		)
		panel.add(
			Box().apply {
				x = paneX
				y = HEADER
				width = Theme.STROKE
				height = PANEL_HEIGHT - HEADER
				background = Theme.border
			}
		)
		panel.add(
			Text("LIVE PREVIEW").apply {
				x = paneX + 10.0
				y = HEADER + 9.0
				scale = 0.62
				color = Theme.muted
			}
		)
		panel.add(
			HudPreview(hud).apply {
				x = paneX + 10.0
				y = HEADER + 22.0
				width = PREVIEW_WIDTH - 20.0
				height = PANEL_HEIGHT - HEADER - 22.0 - 40.0
			}
		)
		panel.add(
			Paragraph("Drag it into place in the HUD editor. Changes save when you close.", 0.6, 3).apply {
				x = paneX + 10.0
				y = PANEL_HEIGHT - 32.0
				width = PREVIEW_WIDTH - 20.0
			}
		)
	}

	/** Restores declared defaults, keeping whether the module is on and its HUD placement. */
	private fun reset() {
		val kept = setOf("enabled", "position", "scale", "locked")
		for ((key, value) in mod.settings.defaults()) {
			if (key !in kept) mod.settings.values[key] = value
		}
		ModSettingsStore.save(mod)
		playRows()
	}

	private fun playRows() {
		rows.forEachIndexed { index, (_, appear) ->
			appear.play(0.0, 1.0, MotionToken.STANDARD, index * 30L)
		}
	}

	override fun onEntrance() {
		if (started) playRows()
	}

	override fun updateMenu() {
		if (!started) {
			started = true
			playRows()
		}
	}

	override fun afterRender() {
		firstLoad = false
	}

	/** The old ordered-value contract is isolated to external declarations using the bridge. */
	private fun synchroniseControls(section: SettingsSection) {
		if (section !is SettingsGroup) return
		applySettingValues(mod, section.controls.filterIsInstance<SettingControl>(), firstLoad)
	}

	override fun exit() {
		ModSettingsStore.save(mod)
	}

	/** Back arrow plus label. */
	private class BackButton(label: String, onClick: () -> Unit) : Button(label, onClick) {
		override fun draw(renderer: GuiRenderer) {
			super.draw(renderer)
			Glyphs.draw(renderer, GlyphShape.BACK, left + 4.0 * worldScaleX, top + (measuredHeight - 10.0) / 2 * worldScaleY, 10.0 * worldScaleX, Theme.text)
		}

		override fun caption() = "   $text"
	}

	/**
	 * The module's own HUD content over a sky-and-grass backdrop, rebuilt each frame from its live
	 * settings, scaled to fit.
	 */
	private class HudPreview(private val hud: HudMod) : Element() {
		private val legacy =
			object : Screen(false) {
				override fun renderScreen() {
					render()
				}
			}
		private var group: ElementGroup? = null
		private var fit = 1.0

		init {
			onUpdate = {
				ScreenController.withBaseRenderer {
					legacy.preRender()
					val previous = hud.showPreview
					hud.showPreview = true
					try {
						if (hud.width > 0.0 && hud.height > 0.0) {
							val built = ElementGroup("preview", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
							hud.buildContent(built)
							legacy.addChild(built)
							group = built
							fit = minOf((measuredWidth - 12.0) / hud.width, (measuredHeight - 12.0) / hud.height, 1.6)
						} else group = null
					} finally {
						hud.showPreview = previous
					}
				}
			}
		}

		override fun draw(renderer: GuiRenderer) {
			val radius = Theme.CARD_RADIUS * worldScaleX
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, GRASS)
			renderer.drawRoundedRectangle(left, top, right - left, (bottom - top) * 0.42, radius, SKY)
			renderer.drawRectangle(left, top + (bottom - top) * 0.42 - radius, right - left, radius, SKY)
			val built = group ?: return
			val scale = fit * worldScaleX
			built.localX = left + ((right - left) - hud.width * scale) / 2
			built.localY = top + ((bottom - top) - hud.height * scale) / 2
			built.localScaleX = scale
			built.localScaleY = scale
			ScreenController.withBaseRenderer { legacy.renderScreen() }
		}

		companion object {
			private val SKY = Color(0x7fa6e8)
			private val GRASS = Color(0x5e7f3a)
		}
	}

	companion object {
		const val SEPARATION = 10.0
		private const val HEADER = 44.0
		private const val PREVIEW_WIDTH = 150.0
	}
}
