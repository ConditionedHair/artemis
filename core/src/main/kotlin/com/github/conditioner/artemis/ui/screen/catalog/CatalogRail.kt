package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Lockup
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.motion.Stage
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANEL_HEIGHT
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class CatalogRail(
	private val mods: List<ConfigurableMod>,
	private val category: () -> ModCategory?,
	private val choose: (ModCategory?) -> Unit,
	editHud: () -> Unit,
	stage: Stage,
) : ComponentWithChildren<ComponentStyles>() {
	private val categories = listOf<ModCategory?>(null) + ModCategory.entries
	private val line = Animated(0.0, MotionToken.LINE)

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = WIDTH, height = PANEL_HEIGHT)
		children(background())
		children(
			stage.draw(MenuScreen.verticalLine(WIDTH - Theme.STROKE, 0.0, PANEL_HEIGHT), 40),
			stage.settle(Lockup(), 60).configure { bounds = BoundingBox(PADDING, 14.0) },
		)
		children(categories.mapIndexed { index, entry -> stage.settle(categoryItem(index, entry), 80L + index * 24) })
		children(
			stage.settle(Block(), 80).configure {
				bounds = BoundingBox(PADDING, width = INSIDE, height = Theme.STROKE)
				style { backgroundColor = colorScheme.white }
				on<Updated> {
					line.animateTo(categories.indexOf(category()).toDouble())
					bounds.y = ITEMS_TOP + ITEM_HEIGHT * (line.value + 1) - Theme.STROKE
				}
			},
			stage.settle(Label("Reduce motion"), 180).configure {
				bounds = BoundingBox(PADDING, SWITCH_TOP + 4.2)
				style {
					fontSize = Theme.SMALL_SIZE
					color = colorScheme.muted
				}
			},
			stage.settle(Toggle(ClientPreferences.reduceMotion.value), 180).configure {
				bounds = BoundingBox(PADDING + INSIDE - Toggle.TRACK_WIDTH, SWITCH_TOP)
				onChange(ClientPreferences::setReduceMotion)
				on<Updated> { checked = ClientPreferences.reduceMotion.value }
			},
			stage.settle(Button("Edit HUD", ButtonLook.PRIMARY), 200).configure {
				bounds = BoundingBox(PADDING, PANEL_HEIGHT - PADDING - Theme.CONTROL_HEIGHT, INSIDE)
				on<Updated> { visible = ArtemisClient.platform.player != null }
				on<Clicked> { editHud() }
			},
		)
	}

	private fun background(): List<Component<*>> {
		val edge = Theme.STROKE
		val inside = PANEL_HEIGHT - edge * 2
		return listOf(
			Block().configure {
				bounds = BoundingBox(edge, edge, WIDTH - edge, inside)
				style {
					backgroundColor = colorScheme.black
					borderRadius = Theme.PANEL_RADIUS - edge
				}
			},
			Block().configure {
				bounds = BoundingBox(WIDTH - Theme.PANEL_RADIUS, edge, Theme.PANEL_RADIUS, inside)
				style { backgroundColor = colorScheme.black }
			},
		)
	}

	private fun categoryItem(index: Int, entry: ModCategory?) =
		RailItem(entry?.label ?: "All", { category() == entry }) { mods.count(CatalogFilter(entry)::matches) }.configure {
			bounds = BoundingBox(PADDING, ITEMS_TOP + ITEM_HEIGHT * index, INSIDE, ITEM_HEIGHT)
			on<Clicked> { choose(entry) }
		}

	private class RailItem(label: String, private val current: () -> Boolean, private val count: () -> Int) :
		Button(label, ButtonLook.GHOST) {
		private val lit = Animated(0.0, MotionToken.TOUCH, essential = true)

		override fun render(renderer: GuiRenderer) {
			lit.animateTo(if (current()) 1.0 else 0.0)
			focusRing(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS)
			val ink = Motion.mix(colorScheme.muted, colorScheme.white, maxOf(lit.value, highlight))
			text(renderer, text, 0.0, textTop(renderer, Theme.BODY_SIZE), ink, Theme.BODY_SIZE)
			val number = count().toString()
			val numberLeft = measuredWidth - renderer.stringWidth(number) * Theme.SMALL_SIZE
			text(renderer, number, numberLeft, textTop(renderer, Theme.SMALL_SIZE), colorScheme.muted, Theme.SMALL_SIZE)
		}
	}

	companion object {
		const val WIDTH = 104.0
		private const val PADDING = 12.0
		private const val INSIDE = WIDTH - PADDING * 2
		private const val ITEMS_TOP = 41.0
		private const val ITEM_HEIGHT = 22.0
		private const val SWITCH_TOP = 269.0
	}
}
