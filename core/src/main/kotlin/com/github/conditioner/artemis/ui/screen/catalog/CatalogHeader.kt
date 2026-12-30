package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Glyph
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Segmented
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class CatalogHeader(
	private val mods: List<ConfigurableMod>,
	headerWidth: Double,
	category: () -> ModCategory?,
	search: (String) -> Unit,
	changeDensity: (CatalogDensity) -> Unit,
	close: () -> Unit,
) : ComponentWithChildren<ComponentStyles>() {
	init {
		val closeLeft = headerWidth - 14.0 - 22.0
		val densityLeft = closeLeft - 6.0 - DENSITY_WIDTH
		val searchLeft = densityLeft - 6.0 - SEARCH_WIDTH
		layout = StackLayout()
		bounds = BoundingBox(width = headerWidth, height = DIVIDER_TOP + Theme.STROKE)
		children(
			Label().configure {
				bounds = BoundingBox(14.0, 12.0)
				style { fontSize = 1.5 }
				on<Updated> { text = category()?.label ?: "Modules" }
			},
			Label().configure {
				bounds = BoundingBox(14.0, 32.0)
				style {
					fontSize = 0.7
					color = colorScheme.muted
				}
				on<Updated> { text = summary() }
			},
			TextField(placeholder = "Find a module").configure {
				bounds = BoundingBox(searchLeft, 12.0, SEARCH_WIDTH, 22.0)
				style {
					backgroundColor = colorScheme.surface
					padding = Padding(left = 18.0, right = 6.0)
				}
				onChange { search(it.trim()) }
			},
			Glyph(GlyphShape.SEARCH, 9.0).configure {
				bounds = BoundingBox(searchLeft + 6.0, 18.5)
				enabled = false
				style { color = colorScheme.muted }
			},
			Segmented(CatalogDensity.entries, CatalogDensity.current, CatalogDensity::glyph).configure {
				bounds = BoundingBox(densityLeft, 12.0, DENSITY_WIDTH, 22.0)
				onChange(changeDensity)
			},
			Button().configure {
				bounds = BoundingBox(closeLeft, 12.0, 22.0, 22.0)
				children(Glyph(GlyphShape.CLOSE, 11.0).configure { bounds = BoundingBox(5.5, 5.5) })
				on<Clicked> { close() }
			},
			Block().configure {
				bounds = BoundingBox(y = DIVIDER_TOP, width = headerWidth, height = Theme.STROKE)
				style { backgroundColor = colorScheme.border }
			},
		)
	}

	private fun summary() = "${mods.count { it.enabled.value }} of ${mods.size} enabled"

	private companion object {
		const val DIVIDER_TOP = 46.0
		const val DENSITY_WIDTH = 44.0
		const val SEARCH_WIDTH = 126.0
	}
}
