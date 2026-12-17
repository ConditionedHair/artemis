package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.resolvedCategory
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.MoonshotMark
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.ArtemisMark
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Glyph
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Glyphs
import com.github.conditioner.artemis.ui.retained.Grid
import com.github.conditioner.artemis.ui.retained.Icon
import com.github.conditioner.artemis.ui.retained.Paragraph
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.TextField
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle
import com.github.conditioner.artemis.ui.retained.Wordmark

/**
 * The module browser: a category rail, live search and one card per module. Filtering keeps every
 * card, control and search state; visible cards re-enter with the staggered entrance.
 */
open class ModCatalogScreen(
	private val mods: List<ConfigurableMod>,
	skipAnimation: Boolean,
) : MenuScreen(skipAnimation) {
	private class Card(val mod: ConfigurableMod, val box: Box) {
		val appear = Animated(1.0, MotionToken.ENTER)
	}

	private val cards = mutableListOf<Card>()
	private var category: ModCategory? = null
	private var query = ""
	private lateinit var mark: ArtemisMark
	private lateinit var empty: Box
	private lateinit var content: com.github.conditioner.artemis.ui.retained.Scroll

	override fun buildMenu() {
		buildRail()
		val main =
			panel.add(
				Box().apply {
					x = RAIL_WIDTH
					width = PANEL_WIDTH - RAIL_WIDTH
					height = PANEL_HEIGHT
				}
			)
		val mainWidth = main.width
		main.add(
			Text().apply {
				x = 14.0
				y = 12.0
				scale = 1.5
				onUpdate = { text = category?.label ?: "Modules" }
			}
		)
		main.add(
			Text().apply {
				x = 14.0
				y = 32.0
				scale = 0.7
				color = Theme.muted
				onUpdate = {
					val enabled = mods.count { it.enabled.value }
					text = "$enabled of ${mods.size} enabled - changes apply immediately"
				}
			}
		)
		val search =
			main.add(
				TextField(placeholder = "Find a module") {
					query = it.trim()
					refresh()
				}
					.apply {
						x = mainWidth - 14.0 - 22.0 - 6.0 - 150.0
						y = 12.0
						width = 150.0
						height = 22.0
						leadingInset = 18.0
						background = Theme.surface
					}
			)
		main.add(
			Glyph(GlyphShape.SEARCH, 9.0).apply {
				x = search.x + 6.0
				y = search.y + 6.5
				color = Theme.muted
				enabled = false
			}
		)
		main.glyphButton(GlyphShape.CLOSE) { closeMenu() }.apply {
			x = mainWidth - 14.0 - 22.0
			y = 12.0
		}
		main.add(
			Box().apply {
				y = 46.0
				width = mainWidth
				height = Theme.STROKE
				background = Theme.border
			}
		)
		content =
			main.add(
				com.github.conditioner.artemis.ui.retained.Scroll().apply {
					x = 14.0
					y = 54.0
					width = mainWidth - 28.0 - 6.0
					height = PANEL_HEIGHT - y - 10.0
				}
			)
		val grid =
			content.add(
				Grid(columns = 3).apply {
					width = content.width
					gap = 7.0
				}
			)
		val cardWidth = (content.width - 14.0) / 3.0
		mods.forEach { mod -> cards.add(Card(mod, grid.add(card(mod, cardWidth)))) }
		empty =
			content.add(
				Box().apply {
					width = content.width
					height = 80.0
					visible = false
					add(Text("No modules match").apply { y = 26.0; x = (content.width - 84.0) / 2 })
					add(
						Text("Try another name or clear the search.").apply {
							y = 42.0
							scale = 0.75
							color = Theme.muted
							x = (content.width - 140.0) / 2
						}
					)
				}
			)
		cards.forEach { card ->
			card.box.onUpdate.let { previous ->
				card.box.onUpdate = {
					previous?.invoke()
					val shown = card.appear.value
					card.box.opacity = shown.coerceIn(0.0, 1.0)
					card.box.offsetY += 4.0 * (1 - shown)
				}
			}
		}
	}

	private fun buildRail() {
		panel.add(
			Box().apply {
				x = Theme.STROKE
				y = Theme.STROKE
				width = RAIL_WIDTH - Theme.STROKE
				height = PANEL_HEIGHT - Theme.STROKE * 2
				background = Theme.ink
				cornerRadius = Theme.PANEL_RADIUS
			}
		)
		// Square the rail's right corners where it meets the content area.
		panel.add(
			Box().apply {
				x = RAIL_WIDTH - 12.0
				y = Theme.STROKE
				width = 12.0
				height = PANEL_HEIGHT - Theme.STROKE * 2
				background = Theme.ink
			}
		)
		panel.add(
			Box().apply {
				x = RAIL_WIDTH
				width = Theme.STROKE
				height = PANEL_HEIGHT
				background = Theme.border
			}
		)
		mark =
			panel.add(
				ArtemisMark(16.0, MoonshotMark.MENU_TIME_SCALE).apply {
					x = 12.0
					y = 12.0
				}
			)
		panel.add(Wordmark(1.0).apply { x = 33.0; y = 14.0 })
		val entries = listOf<ModCategory?>(null) + ModCategory.entries
		entries.forEachIndexed { index, entry ->
			panel.add(
				RailItem(entry?.label ?: "All", { if (entry == null) mods.size else mods.count { it.resolvedCategory == entry } }) {
					category = entry
					refresh()
				}
					.apply {
						x = 8.0
						y = 40.0 + index * 22.0
						width = RAIL_WIDTH - 16.0
						height = 20.0
						onUpdate = { selected = category == entry }
					}
			)
		}
		panel.add(
			Text("Reduce motion").apply {
				x = 12.0
				y = PANEL_HEIGHT - 55.0
				scale = 0.72
				color = Theme.muted
			}
		)
		panel.add(
			Toggle(ClientPreferences.reduceMotion.value) { ClientPreferences.setReduceMotion(it) }
				.apply {
					x = RAIL_WIDTH - 8.0 - 24.0
					y = PANEL_HEIGHT - 60.0
					width = 24.0
					height = 16.0
					onUpdate = { checked = ClientPreferences.reduceMotion.value }
				}
		)
		panel.add(
			Button("Edit HUD layout") {
				animateClose { ScreenController.show(HudEditorScreen(ModRegistry.findMods(HudMod::class.java))) }
			}
				.apply {
					primary = true
					x = 8.0
					y = PANEL_HEIGHT - 34.0
					width = RAIL_WIDTH - 16.0
					height = 24.0
				}
		)
	}

	private fun card(mod: ConfigurableMod, cardWidth: Double): Box {
		val fill = Animated(if (mod.enabled.value) 1.0 else 0.0, MotionToken.QUICK, essential = true)
		val lift = Animated(0.0, MotionToken.QUICK)
		return Box().apply {
			width = cardWidth
			height = 70.0
			cornerRadius = Theme.CARD_RADIUS
			onUpdate = {
				fill.animateTo(if (mod.enabled.value) 1.0 else 0.0)
				lift.animateTo(if (hovered) 1.0 else 0.0)
				offsetY = -lift.value
				background = Motion.mix(Theme.surface, Theme.cardOn, fill.value)
				borderColor =
					Motion.mix(Motion.mix(Theme.border, Theme.cardOnBorder, fill.value), Theme.muted, lift.value * 0.35)
			}
			add(
				Box().apply {
					x = 8.0
					y = 8.0
					width = 18.0
					height = 18.0
					cornerRadius = 5.0
					onUpdate = { background = Motion.mix(Theme.raised, Theme.violet, fill.value) }
					add(
						Icon(UiIcon.forModule(mod.id)).apply {
							x = 3.0
							y = 3.0
							width = 12.0
							height = 12.0
						}
					)
				}
			)
			add(
				Text(mod.displayName).apply {
					x = 32.0
					y = 8.0
					scale = 0.85
					width = (cardWidth - 32.0 - 30.0) / scale
				}
			)
			add(
				Text(mod.resolvedCategory.label).apply {
					x = 32.0
					y = 19.0
					scale = 0.65
					color = Theme.muted
				}
			)
			add(
				Toggle(mod.enabled.value) { mod.enabled.value = it }
					.apply {
						x = cardWidth - 30.0
						y = 8.0
						width = 24.0
						height = 18.0
						onUpdate = { checked = mod.enabled.value }
					}
			)
			add(
				Paragraph(mod.description, 0.66, 2).apply {
					x = 8.0
					y = 33.0
					width = cardWidth - 16.0
				}
			)
			add(
				LinkButton("Settings") { openSettings(mod) }
					.apply {
						x = 5.0
						y = 53.0
						width = 52.0
						height = 14.0
					}
			)
		}
	}

	private fun openSettings(mod: ConfigurableMod) {
		ScreenController.close(this)
		ScreenController.show(
			ModSettingsScreen(mod, true) {
				arriveBy(Entrance.POP)
				ScreenController.show(this)
			}
		)
	}

	private fun refresh() {
		var index = 0
		cards.forEach { card ->
			val matches =
				(category == null || card.mod.resolvedCategory == category) &&
					(query.isEmpty() || card.mod.displayName.contains(query, ignoreCase = true))
			card.box.visible = matches
			if (matches) card.appear.play(0.0, 1.0, MotionToken.ENTER, Motion.stagger(index++))
		}
		empty.visible = index == 0
		content.offset = 0.0
	}

	override fun onEntrance() {
		if (::mark.isInitialized) {
			mark.replay()
			refresh()
		}
	}

	override fun updateMenu() {
		// The first show builds lazily, after init; start the entrance on that first frame.
		if (!started) {
			started = true
			mark.replay()
			refresh()
		}
	}

	private var started = false

	override fun exit() {
		mods.forEach(ModSettingsStore::save)
	}

	/** A rail category: label, count and a selected tint. */
	private class RailItem(label: String, private val count: () -> Int, onClick: () -> Unit) :
		Button(label, onClick) {
		var selected = false
		private val tint = Animated(0.0, MotionToken.QUICK, essential = true)

		init {
			borderColor = null
		}

		override fun draw(renderer: GuiRenderer) {
			tint.animateTo(if (selected) 1.0 else if (hovered || focused) 0.5 else 0.0)
			val strength = tint.value
			if (strength > 0.0) {
				roundedRectangleAt(renderer, Motion.mix(Theme.ink, Theme.selected, strength))
			}
			val scale = 0.85
			renderer.drawString(text, left + 8.0 * worldScaleX, top + (measuredHeight - renderer.fontHeight * scale) / 2 * worldScaleY, scale * worldScaleX, scale * worldScaleY, if (selected) LABEL_SELECTED else Theme.text)
			val number = count().toString()
			renderer.drawString(number, left + (measuredWidth - 6.0 - renderer.getStringWidth(number) * 0.7) * worldScaleX, top + (measuredHeight - renderer.fontHeight * 0.7) / 2 * worldScaleY, 0.7 * worldScaleX, 0.7 * worldScaleY, Theme.muted)
		}

		private fun roundedRectangleAt(renderer: GuiRenderer, color: java.awt.Color) {
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, Theme.CONTROL_RADIUS * worldScaleX, color)
		}
	}

	/** Text action with a leading glyph, brightening on hover. */
	private class LinkButton(label: String, onClick: () -> Unit) : Button(label, onClick) {
		private val glow = Animated(0.0, MotionToken.QUICK, essential = true)

		init {
			borderColor = null
		}

		override fun draw(renderer: GuiRenderer) {
			glow.animateTo(if (hovered || focused) 1.0 else 0.0)
			val color = Motion.mix(Theme.muted, Theme.text, glow.value)
			Glyphs.draw(renderer, GlyphShape.SLIDERS, left + 3.0 * worldScaleX, top + 3.0 * worldScaleY, 8.0 * worldScaleX, color)
			renderer.drawString(text, left + 14.0 * worldScaleX, top + (measuredHeight - renderer.fontHeight * 0.72) / 2 * worldScaleY, 0.72 * worldScaleX, 0.72 * worldScaleY, color)
		}
	}

	companion object {
		const val RAIL_WIDTH = 120.0
		private val LABEL_SELECTED = java.awt.Color(0xd6ccff)
	}
}
