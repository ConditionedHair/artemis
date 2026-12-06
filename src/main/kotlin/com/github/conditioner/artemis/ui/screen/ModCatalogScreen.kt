package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.LoadedMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Grid
import com.github.conditioner.artemis.ui.retained.Icon
import com.github.conditioner.artemis.ui.retained.IconButton
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.TextField
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.Toggle

/** Searchable lunar cards. Filtering retains each card, control and search state. */
open class ModCatalogScreen(
	private val loadedMods: List<LoadedMod<ConfigurableMod>>,
	skipAnimation: Boolean,
) : MenuScreen(skipAnimation) {
	override val title = "Modules"
	override val subtitle = "A client that feels like yours."

	override fun buildMenu() {
		content.y = 132.0
		content.height = PANEL_HEIGHT - content.y - 32.0
		val grid =
			content.add(
				Grid(columns = 3).apply {
					width = content.width
					gap = Theme.GAP
				}
			)
		val cards = loadedMods.map { loaded ->
			val mod = loaded.mod
			val cardWidth = (content.width - Theme.GAP * 2) / 3.0
			val card =
				grid.add(
					Box().apply {
						width = cardWidth
						height = 72.0
						background = Theme.surface
						borderColor = Theme.border
						cornerRadius = Theme.CONTROL_RADIUS
						onUpdate = {
							background = if (hovered) Theme.control else Theme.surface
							borderColor = if (hovered) Theme.accent else Theme.border
						}
						add(
							Icon(UiIcon.forModule(loaded.id)).apply {
								x = 10.0
								y = 10.0
								width = 16.0
								height = 16.0
							}
						)
						add(
							Text(loaded.displayName).apply {
								x = 34.0
								y = 13.0
								width = (cardWidth - 42.0) / .9
								scale = .9
							}
						)
						add(
							Text().apply {
								x = 10.0
								y = 33.0
								scale = .75
								onUpdate = {
									val enabled = mod.settings.getBoolean("enabled")
									text = if (enabled) "Enabled" else "Disabled"
									color = if (enabled) Theme.accent else Theme.muted
								}
							}
						)
						add(
							IconButton(UiIcon.SETTINGS, "Settings") {
								ScreenController.close(this@ModCatalogScreen)
								ScreenController.show(
									ModSettingsScreen(mod, true) { ScreenController.show(this@ModCatalogScreen) }
								)
							}
								.apply {
									x = 5.0
									y = 42.0
									background = Theme.surface
									borderColor = null
								}
						)
						add(
							Toggle(mod.settings.getBoolean("enabled")) { enabled ->
								mod.settings["enabled"] = enabled
							}
								.apply {
									x = cardWidth - 40.0
									y = 46.0
									width = 30.0
									height = 20.0
									onUpdate = { checked = mod.settings.getBoolean("enabled") }
								}
						)
					}
				)
			loaded.displayName to card
		}
		val empty =
			content.add(
				Text("No modules match your search.").apply {
					y = 16.0
					color = Theme.muted
					visible = false
				}
			)
		panel.add(
			TextField(placeholder = "Find a module...") { query ->
				cards.forEach { (name, card) -> card.visible = name.contains(query.trim(), ignoreCase = true) }
				empty.visible = cards.none { it.second.visible }
				content.offset = 0.0
			}
				.apply {
					x = Theme.INSET
					y = 98.0
					width = content.width - 92.0
					height = 26.0
				}
		)
		panel.add(
			Text().apply {
				x = Theme.INSET + content.width - 76.0
				y = 107.0
				scale = .75
				color = Theme.muted
				onUpdate = {
					val count = cards.count { it.second.visible }
					text = "$count ${if (count == 1) "module" else "modules"}"
				}
			}
		)
	}

	override fun exit() {
		loadedMods.forEach { loaded ->
			ModRegistry.findRegistration(loaded.mod)?.let(ModSettingsStore::saveSettings)
		}
	}
}
