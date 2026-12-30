package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Icon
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
import java.awt.Color

internal abstract class ModuleTile(
	val mod: ConfigurableMod,
	tileWidth: Double,
	tileHeight: Double,
	radius: Double,
	private val rise: Double,
	private val openSettings: () -> Unit,
) : ComponentWithChildren<ComponentStyles>() {
	private val appear = Animated(1.0, MotionToken.ENTER)
	private val fill = Animated(enabledFill(), MotionToken.QUICK, essential = true)
	private val lift = Animated(0.0, MotionToken.QUICK)

	protected val strength: Double
		get() = fill.value

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = tileWidth, height = tileHeight)
		style { borderRadius = radius }
		on<Updated> { animate() }
	}

	fun enter(index: Int) = appear.play(0.0, 1.0, MotionToken.ENTER, Motion.stagger(index))

	private fun enabledFill() = if (mod.enabled.value) 1.0 else 0.0

	private fun animate() {
		fill.animateTo(enabledFill())
		lift.animateTo(if (hovered) 1.0 else 0.0)
		val shown = appear.value
		opacity = shown
		offsetY = 4.0 * (1 - shown) - rise * lift.value
		val outline = Motion.mix(colorScheme.border, colorScheme.cardOnBorder, fill.value)
		style {
			backgroundColor = Motion.mix(colorScheme.surface, colorScheme.cardOn, fill.value)
			border = Border(Motion.mix(outline, colorScheme.muted, lift.value * 0.35))
		}
	}

	protected fun icon(x: Double, y: Double, size: Double, glyph: Double) =
		Block(StackLayout()).configure {
			val inset = (size - glyph) / 2
			bounds = BoundingBox(x, y, size, size)
			style { borderRadius = size * ICON_ROUNDING }
			on<Updated> { style { backgroundColor = Motion.mix(colorScheme.raised, colorScheme.violet, strength) } }
			children(Icon(UiIcon.forModule(mod.id)).configure { bounds = BoundingBox(inset, inset, glyph, glyph) })
		}

	protected fun controls(right: Double, middle: Double) =
		arrayOf(
			SettingsButton().configure {
				bounds = BoundingBox(right - TOGGLE_WIDTH - SETTINGS_SIZE, middle - SETTINGS_SIZE / 2, SETTINGS_SIZE, SETTINGS_SIZE)
				on<Clicked> { openSettings() }
			},
			Toggle(mod.enabled.value).configure {
				bounds = BoundingBox(right - TOGGLE_WIDTH, middle - SETTINGS_SIZE / 2, TOGGLE_WIDTH, SETTINGS_SIZE)
				onChange { mod.enabled.value = it }
				on<Updated> { checked = mod.enabled.value }
			},
		)

	private class SettingsButton : Button() {
		private val glow = Animated(0.0, MotionToken.QUICK, essential = true)

		override fun render(renderer: GuiRenderer) {
			glow.animateTo(if (hovered || focused) 1.0 else 0.0)
			if (glow.value > 0.0) {
				val backing = colorScheme.hover
				val tint = Color(backing.red, backing.green, backing.blue, (255 * glow.value.coerceIn(0.0, 1.0)).toInt())
				roundedRectangle(renderer, 1.0, 1.0, measuredWidth - 2.0, measuredHeight - 2.0, Theme.CONTROL_RADIUS - 1.0, tint)
			}
			val inset = (measuredWidth - GLYPH_SIZE) / 2
			Glyphs.draw(
				renderer,
				GlyphShape.SLIDERS,
				left + inset * worldScale,
				top + inset * worldScale,
				GLYPH_SIZE * worldScale,
				Motion.mix(colorScheme.muted, colorScheme.text, glow.value),
			)
		}
	}

	private companion object {
		const val ICON_ROUNDING = 0.28
		const val TOGGLE_WIDTH = 24.0
		const val SETTINGS_SIZE = 18.0
		const val GLYPH_SIZE = 10.0
	}
}
