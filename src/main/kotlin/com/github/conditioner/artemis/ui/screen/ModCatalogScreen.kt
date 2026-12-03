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

/** Compact, searchable cards. Filtering retains each card and its state. */
open class ModCatalogScreen(
    private val loadedMods: List<LoadedMod<ConfigurableMod>>,
    skipAnimation: Boolean,
) : MenuScreen(skipAnimation) {
    override val title = "Modules"
    override val subtitle = "Your client, your way"

    override fun buildMenu() {
        content.y = 82.0
        content.height -= 30.0
        val grid =
            content.add(
                Grid(columns = 3).apply {
                    width = content.width
                    gap = 6.0
                }
            )
        val cards = loadedMods.map { loaded ->
            val mod = loaded.mod
            val cardWidth = (content.width - 12.0) / 3.0
            val card =
                grid.add(
                    Box().apply {
                        width = cardWidth
                        height = 56.0
                        background = Theme.surface
                        add(
                            Icon(UiIcon.forModule(loaded.id)).apply {
                                x = 8.0
                                y = 6.0
                                width = 16.0
                                height = 16.0
                            }
                        )
                        add(
                            Text(loaded.displayName).apply {
                                x = 30.0
                                y = 9.0
                                width = (cardWidth - 38.0) / 0.9
                                scale = 0.9
                            }
                        )
                        add(
                            IconButton(UiIcon.SETTINGS, "Settings") {
                                    ScreenController.close(this@ModCatalogScreen)
                                    ScreenController.show(
                                        ModSettingsScreen(mod, true) {
                                            ScreenController.show(this@ModCatalogScreen)
                                        }
                                    )
                                }
                                .apply {
                                    x = 5.0
                                    y = 26.0
                                    background = Theme.surface
                                }
                        )
                        add(
                            Toggle(mod.settings.getBoolean("enabled")) { enabled ->
                                    mod.settings["enabled"] = enabled
                                }
                                .apply {
                                    x = cardWidth - 36.0
                                    y = 29.0
                                    width = 30.0
                                    height = 21.0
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
                    y = 12.0
                    color = Theme.muted
                    visible = false
                }
            )
        panel.add(
            TextField(placeholder = "Search modules...") { query ->
                    cards.forEach { (name, card) ->
                        card.visible = name.contains(query.trim(), ignoreCase = true)
                    }
                    empty.visible = cards.none { it.second.visible }
                    content.offset = 0.0
                }
                .apply {
                    x = 14.0
                    y = 52.0
                    width = content.width
                    height = 23.0
                }
        )
    }

    override fun exit() {
        for (loaded in loadedMods) {
            ModRegistry.findRegistration(loaded.mod)?.let(ModSettingsStore::saveSettings)
        }
    }
}
