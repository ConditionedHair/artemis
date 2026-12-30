package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.GridLayout
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class ModuleList(mods: List<ConfigurableMod>, listWidth: Double, openSettings: (ConfigurableMod) -> Unit) {
	private val cards = mods.map { ModuleCard(it, (listWidth - CARD_GAP * 2) / CARD_COLUMNS) { openSettings(it) } }
	private val rows = mods.map { ModuleRow(it, (listWidth - ROW_GAP.x) / ROW_COLUMNS) { openSettings(it) } }
	private val cardGrid = grid(cards, listWidth, CARD_COLUMNS, Gap(CARD_GAP))
	private val rowGrid = grid(rows, listWidth, ROW_COLUMNS, ROW_GAP)
	private val empty = emptyMessage(listWidth)

	val view =
		Scroll().configure {
			bounds.width = listWidth
			children(
				cardGrid,
				rowGrid,
				empty,
			)
		}

	fun show(filter: CatalogFilter, density: CatalogDensity) {
		val compact = density == CatalogDensity.COMPACT
		cardGrid.visible = !compact
		rowGrid.visible = compact
		val tiles = if (compact) rows else cards
		tiles.forEach { it.visible = filter.matches(it.mod) }
		val shown = tiles.filter { it.visible }
		shown.forEachIndexed { index, card -> card.enter(index) }
		empty.visible = shown.isEmpty()
		view.offset = 0.0
	}

	private fun grid(tiles: List<ModuleTile>, gridWidth: Double, columns: Int, spacing: Gap) =
		Block(GridLayout(columns)).configure {
			bounds.width = gridWidth
			layout { gap = spacing }
			children(tiles)
		}

	private fun emptyMessage(listWidth: Double) =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = listWidth, height = 80.0)
			visible = false
			children(
				Label("No modules match").configure { bounds = BoundingBox((listWidth - 84.0) / 2, 26.0) },
				Label("Try another name or clear the search.").configure {
					bounds = BoundingBox((listWidth - 140.0) / 2, 42.0)
					style {
						fontSize = 0.75
						color = colorScheme.muted
					}
				},
			)
		}

	private companion object {
		const val CARD_COLUMNS = 3
		const val CARD_GAP = 7.0
		const val ROW_COLUMNS = 2
		val ROW_GAP = Gap(6.0, 3.0)
	}
}
