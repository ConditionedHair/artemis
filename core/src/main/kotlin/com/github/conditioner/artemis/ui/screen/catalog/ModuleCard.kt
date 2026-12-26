package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.resolvedCategory
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Icon
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Paragraph
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.style.Border
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class ModuleCard(val mod: ConfigurableMod, cardWidth: Double, openSettings: () -> Unit) :
	ComponentWithChildren<ComponentStyles>() {
	private val appear = Animated(1.0, MotionToken.ENTER)
	private val fill = Animated(enabledFill(), MotionToken.QUICK, essential = true)
	private val lift = Animated(0.0, MotionToken.QUICK)

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = cardWidth, height = 70.0)
		style { borderRadius = Theme.CARD_RADIUS }
		on<Updated> { animate() }
		children(
			icon(),
			Label(mod.displayName).configure {
				bounds = BoundingBox(32.0, 8.0, cardWidth - 32.0 - 30.0)
				style { fontSize = 0.85 }
			},
			Label(mod.resolvedCategory.label).configure {
				bounds = BoundingBox(32.0, 19.0)
				style {
					fontSize = 0.65
					color = colorScheme.muted
				}
			},
			Toggle(mod.enabled.value).configure {
				bounds = BoundingBox(cardWidth - 30.0, 8.0, 24.0, 18.0)
				onChange { mod.enabled.value = it }
				on<Updated> { checked = mod.enabled.value }
			},
			Paragraph(mod.description, 2).configure {
				bounds = BoundingBox(8.0, 33.0, cardWidth - 16.0)
				style { fontSize = 0.66 }
			},
			SettingsLink().configure {
				bounds = BoundingBox(5.0, 53.0, 52.0, 14.0)
				on<Clicked> { openSettings() }
			},
		)
	}

	fun enter(index: Int) = appear.play(0.0, 1.0, MotionToken.ENTER, Motion.stagger(index))

	private fun enabledFill() = if (mod.enabled.value) 1.0 else 0.0

	private fun animate() {
		fill.animateTo(enabledFill())
		lift.animateTo(if (hovered) 1.0 else 0.0)
		val shown = appear.value
		opacity = shown
		offsetY = 4.0 * (1 - shown) - lift.value
		val outline = Motion.mix(colorScheme.border, colorScheme.cardOnBorder, fill.value)
		style {
			backgroundColor = Motion.mix(colorScheme.surface, colorScheme.cardOn, fill.value)
			border = Border(Motion.mix(outline, colorScheme.muted, lift.value * 0.35))
		}
	}

	private fun icon() =
		Block(StackLayout()).configure {
			bounds = BoundingBox(8.0, 8.0, 18.0, 18.0)
			style { borderRadius = 5.0 }
			on<Updated> { style { backgroundColor = Motion.mix(colorScheme.raised, colorScheme.violet, fill.value) } }
			children(Icon(UiIcon.forModule(mod.id)).configure { bounds = BoundingBox(3.0, 3.0, 12.0, 12.0) })
		}

	private class SettingsLink : Button("Settings") {
		private val glow = Animated(0.0, MotionToken.QUICK, essential = true)

		override fun render(renderer: GuiRenderer) {
			glow.animateTo(if (hovered || focused) 1.0 else 0.0)
			val color = Motion.mix(colorScheme.muted, colorScheme.text, glow.value)
			Glyphs.draw(renderer, GlyphShape.SLIDERS, left + 3.0 * worldScale, top + 3.0 * worldScale, 8.0 * worldScale, color)
			text(renderer, text, 14.0, (measuredHeight - renderer.fontHeight * 0.72) / 2, color, 0.72)
		}
	}
}
