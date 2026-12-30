package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

enum class ButtonLook {
	OUTLINE,
	PRIMARY,
	GHOST,
	DANGER,
}

open class Button(
	var text: String = "",
	private val look: ButtonLook = ButtonLook.OUTLINE,
	private val glyph: GlyphShape? = null,
) : ComponentWithChildren<ComponentStyles>() {
	private val hoverFade = Animated(0.0, MotionToken.TOUCH, essential = true)

	protected val highlight: Double
		get() = hoverFade.value

	init {
		focusable = true
		layout = StackLayout()
		style {
			fontSize = Theme.BODY_SIZE
			borderRadius = Theme.CONTROL_RADIUS
		}
		on<Pressed> { it.consume() }
		on<Updated> { hoverFade.animateTo(if (effectiveEnabled && (pressed || hovered)) 1.0 else 0.0) }
		on<KeyPressed> {
			if (it.key == KeyMapping.KEY_ENTER || it.key == KeyMapping.KEY_SPACE) {
				it.consume()
				if (!it.repeated) click()
			}
		}
	}

	private fun click() = emit(Clicked((left + right) / 2, (top + bottom) / 2, 0))

	private fun contentWidth(renderer: GuiRenderer): Double {
		val caption = renderer.stringWidth(text) * styles.fontSize
		return caption + if (glyph == null) 0.0 else GLYPH_SIZE + if (text.isEmpty()) 0.0 else GLYPH_GAP
	}

	override fun intrinsicSize(renderer: GuiRenderer): Size {
		val bare = look == ButtonLook.GHOST || look == ButtonLook.DANGER
		return Size(contentWidth(renderer) + if (bare) 0.0 else PADDING * 2, Theme.CONTROL_HEIGHT)
	}

	override fun render(renderer: GuiRenderer) {
		frame(renderer)
		val size = styles.fontSize
		val space = (measuredWidth - contentWidth(renderer)) / 2
		var x = maxOf(0.0, space)
		if (glyph != null) {
			glyph(renderer, glyph, x, GLYPH_SIZE, ink())
			x += GLYPH_SIZE + GLYPH_GAP
		}
		text(renderer, renderer.fitText(text, (measuredWidth - x) / size + ROUNDING), x, textTop(renderer, size), ink(), size)
	}

	protected fun glyph(renderer: GuiRenderer, shape: GlyphShape, x: Double, size: Double, color: Color) =
		Glyphs.draw(renderer, shape, left + x * worldScale, top + (measuredHeight - size) / 2 * worldScale, size * worldScale, color)

	protected fun frame(renderer: GuiRenderer) {
		val radius = styles.borderRadius
		focusRing(renderer, 0.0, 0.0, measuredWidth, measuredHeight, radius)
		val filled = look == ButtonLook.PRIMARY && effectiveEnabled
		if (filled) {
			val fill = Motion.mix(colorScheme.white, colorScheme.silver, highlight)
			roundedRectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, radius, fill)
			return
		}
		if (look == ButtonLook.GHOST || look == ButtonLook.DANGER) return
		if (pressed) roundedRectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, radius, colorScheme.raised)
		val edge = if (effectiveEnabled) Motion.mix(colorScheme.lineStrong, colorScheme.white, highlight) else colorScheme.line
		outline(renderer, 0.0, 0.0, measuredWidth, measuredHeight, radius, edge)
	}

	private fun ink() =
		when {
			!effectiveEnabled -> colorScheme.muted
			look == ButtonLook.PRIMARY -> colorScheme.onWhite
			look == ButtonLook.OUTLINE -> colorScheme.white
			look == ButtonLook.GHOST -> Motion.mix(colorScheme.silver, colorScheme.white, highlight)
			else -> Motion.mix(colorScheme.danger, colorScheme.white, highlight)
		}

	private companion object {
		const val PADDING = 11.0
		const val GLYPH_SIZE = 9.0
		const val GLYPH_GAP = 5.0
		const val ROUNDING = 1e-6
	}
}
