package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.FadedRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.MoonshotMark
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.retained.Glyphs
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.fitText
import java.awt.Color
import java.util.WeakHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal val accentHover = Color(0xd6ccff)

internal fun GuiRenderer.surface(
	x: Double,
	y: Double,
	width: Double,
	height: Double,
	radius: Double,
	fill: Color,
	border: Color,
) {
	drawRoundedRectangle(x, y, width, height, radius, border)
	drawRoundedRectangle(
		x + Theme.STROKE, y + Theme.STROKE, width - Theme.STROKE * 2, height - Theme.STROKE * 2,
		radius - Theme.STROKE, fill,
	)
}

object ControlPainter {
	private const val PUSH_SCALE = 0.8
	private const val VALUE_SCALE = 0.75
	private const val TOOLTIP_SCALE = 0.7
	private const val SMALLEST_SHRINK = 0.75
	private const val PUSH_PADDING = 6.0
	private const val VALUE_INSET = 7.0
	private const val VALUE_GAP = 6.0
	private const val VALUE_LIFT = 1.5
	private const val PRESS_DROP = 1.0
	private const val ICON_SIZE = 10.0
	private const val MARK_SIZE = 9.0
	private const val MARK_GAP = 4.5

	private const val TRACK_WIDTH = 23.0
	private const val TRACK_HEIGHT = 12.0
	private const val MOON_RADIUS = 4.5
	private const val MOON_INSET = 1.5
	private const val MOON_TRAVEL = 11.0
	private const val MOON_ROWS = 12
	private const val CRESCENT = 0.49
	private const val FULL = -1.0

	private const val BAR_HEIGHT = 1.5
	private const val MARKS_BOTTOM = 2.5
	private const val MARKS_GAP = 2.0
	private const val MOST_MARKS = 8
	private const val BAR_BOTTOM = 3.5
	private const val GRIP_RADIUS = 2.5
	private const val GRIP_HALO = 1.0
	private const val NOTCH_HEIGHT = 3.5
	private const val MOST_NOTCHES = 10

	private const val LIP = 2.0
	private const val PULSE_MILLIS = 1_400.0
	private const val PULSE_DEPTH = 0.65
	private const val LISTENING_MOON = 4.0
	private const val LISTENING_GAP = 4.0

	private const val CHECK_SIZE = 12.0
	private const val CHECK_RADIUS = 3.5
	private const val CHECK_GLYPH = 9.0
	private const val RING_STEPS = 5
	private const val CORNER_STEPS = 6
	private const val TAB_BAR = 1.5
	private const val TAB_RADIUS = 2.0
	private const val FOCUS_INSET = 4.0

	private const val TOOLTIP_PADDING = 7.0
	private const val TOOLTIP_OFFSET = 6.0

	private val hoverBorder = Theme.cardOnBorder
	private val disabledBorder = Color(0x22222b)
	private val disabledText = Color(0x8a8798)
	private val dangerInk = Color(0x2b1113)
	private val conflictBorder = Color(0x8e3440)
	private val listeningFill = Color(0x2a1723)
	private val listeningShade = Color(0x4a2a3e)
	private val unboundBorder = Color(0x4a4858)
	private val notch = Color(0x6c6980)
	private val crescentLit = Color(0xb5b2c3)
	private val crater = Color(0xcfc6f5)
	private val holdFill = Color(0x8e3440)
	private val holdInk = Color(0xedebf5)

	private class Crater(val x: Double, val y: Double, val radius: Double)

	private val craters = listOf(Crater(-0.33, -0.27, 0.23), Crater(0.27, 0.33, 0.28), Crater(0.33, -0.4, 0.13))

	private class WidgetMotion(hover: Double, on: Double, grip: Double) {
		val hover = Animated(hover, MotionToken.QUICK, essential = true)
		val on = Animated(on, MotionToken.SPRING)
		val grip = Animated(grip, MotionToken.QUICK)
	}

	private class Look(val fill: Color, val border: Color, val ink: Color)

	private val motions = WeakHashMap<Any, WidgetMotion>()

	fun draw(renderer: GuiRenderer, widget: Any, box: ControlBox, control: Control) {
		if (box.opacity <= 0.0 || box.width <= 0.0 || box.height <= 0.0) return
		val hover = if (box.enabled && (box.hovered || box.focused)) 1.0 else 0.0
		val on = if (control is Control.Switch && control.on) 1.0 else 0.0
		val grip = if (control is Control.Slider && control.dragging) 1.0 else 0.0
		val motion = motions.getOrPut(widget) { WidgetMotion(hover, on, grip) }
		motion.hover.animateTo(hover)
		motion.on.animateTo(on)
		motion.grip.animateTo(grip)
		val faded = FadedRenderer(renderer.menuRenderer).apply { alpha = box.opacity }
		Brush(faded, box, motion).draw(control)
	}

	fun tooltip(
		renderer: GuiRenderer,
		lines: List<String>,
		x: Double,
		y: Double,
		screenWidth: Double,
		screenHeight: Double,
	) {
		val menu = renderer.menuRenderer
		val longest = (screenWidth - TOOLTIP_PADDING * 2).coerceAtLeast(0.0) / TOOLTIP_SCALE
		val shown = lines.map { menu.fitText(it, longest) }
		val lineHeight = menu.fontHeight * TOOLTIP_SCALE
		val width = (shown.maxOfOrNull(menu::stringWidth) ?: return) * TOOLTIP_SCALE + TOOLTIP_PADDING * 2
		val height = lineHeight * shown.size + TOOLTIP_PADDING * 2
		val left = (x + TOOLTIP_OFFSET).coerceAtMost(screenWidth - width).coerceAtLeast(0.0)
		val top = (y + TOOLTIP_OFFSET).coerceAtMost(screenHeight - height).coerceAtLeast(0.0)
		menu.surface(left, top, width, height, Theme.CONTROL_RADIUS, Theme.ink, hoverBorder)
		shown.forEachIndexed { index, line ->
			menu.drawString(
				line, left + TOOLTIP_PADDING, top + TOOLTIP_PADDING + lineHeight * index, TOOLTIP_SCALE, TOOLTIP_SCALE,
				Theme.text,
			)
		}
	}

	private class Fitted(val text: String, val scale: Double, val width: Double)

	private class Brush(val renderer: GuiRenderer, val box: ControlBox, val motion: WidgetMotion) {
		private val hover = motion.hover.value
		private val right = box.x + box.width
		private val bottom = box.y + box.height
		private val drop = if (box.pressed && box.enabled) PRESS_DROP else 0.0

		fun draw(control: Control) {
			when (control) {
				is Control.Push -> push(control)
				is Control.Icon -> icon(control)
				is Control.Switch -> switch(control)
				is Control.Cycle -> cycle(control)
				is Control.Slider -> slider(control)
				is Control.Keycap -> keycap(control)
				is Control.Check -> check(control)
				is Control.Hold -> hold(control)
				is Control.Tab -> tab(control)
				Control.Field -> field()
			}
		}

		private fun push(control: Control.Push) {
			val look = pushLook(control.role)
			surface(look)
			if (control.label.isEmpty()) return
			val markWidth = if (control.branded) MARK_SIZE + MARK_GAP else 0.0
			val space = box.width - control.trailingInset - PUSH_PADDING * 2 - markWidth
			val label = fit(control.label, PUSH_SCALE, space)
			val left = box.x + (box.width - control.trailingInset - markWidth - label.width) / 2
			if (control.branded) {
				MoonshotMark.draw(renderer, left, box.y + (box.height - MARK_SIZE) / 2 + drop, MARK_SIZE)
			}
			text(label, left + markWidth, box.y + box.height / 2 + drop, look.ink)
		}

		private fun hold(control: Control.Hold) {
			val progress = control.progress.coerceIn(0.0, 1.0)
			if (progress <= 0.0 || !box.enabled) {
				push(Control.Push(control.label, ControlRole.DANGER))
				return
			}
			surface(Look(Theme.dangerFill, Theme.dangerBorder, holdInk))
			renderer.drawTriangleStrip(holdOutline(progress), holdFill)
			val label = fit(control.label, PUSH_SCALE, box.width - PUSH_PADDING * 2)
			text(label, box.x + (box.width - label.width) / 2, box.y + box.height / 2 + drop, holdInk)
		}

		private fun holdOutline(progress: Double): List<Pair<Double, Double>> {
			val width = box.width - Theme.STROKE * 2
			val height = box.height - Theme.STROKE * 2
			val radius = Theme.CONTROL_RADIUS - Theme.STROKE
			val end = width * progress
			val corner = (0..CORNER_STEPS).map { radius * (1 - cos(PI / 2 * it / CORNER_STEPS)) }
			val columns = (corner + corner.map { width - it }).filter { it < end }.sorted() + end
			return columns.flatMap { column ->
				val inside = (radius - minOf(column, width - column)).coerceAtLeast(0.0)
				val cut = radius - sqrt((radius * radius - inside * inside).coerceAtLeast(0.0))
				val x = box.x + Theme.STROKE + column
				listOf(x to box.y + Theme.STROKE + cut, x to box.y + Theme.STROKE + height - cut)
			}
		}

		private fun tab(control: Control.Tab) {
			val ink = if (control.selected) Theme.text else Motion.mix(Theme.muted, Theme.text, hover)
			val label = fit(control.label, PUSH_SCALE, box.width - PUSH_PADDING * 2)
			text(label, box.x + (box.width - label.width) / 2, box.y + box.height / 2, if (box.enabled) ink else disabledText)
			ListPainter.tabLine(renderer, box.x, bottom, box.width)
			if (control.selected) {
				renderer.drawRectangle(box.x, bottom - TAB_BAR, box.width, TAB_BAR, valueColor)
			}
			if (box.focused) {
				ring(box.x + FOCUS_INSET, box.y + FOCUS_INSET, box.width - FOCUS_INSET * 2, box.height - FOCUS_INSET * 2, TAB_RADIUS)
			}
		}

		private fun icon(control: Control.Icon) {
			surface(standardLook())
			val color =
				when {
					!box.enabled -> disabledText
					control.lit -> Theme.accent
					else -> Theme.text
				}
			Glyphs.draw(
				renderer, control.shape,
				box.x + (box.width - ICON_SIZE) / 2, box.y + (box.height - ICON_SIZE) / 2 + drop, ICON_SIZE, color,
			)
		}

		private fun switch(control: Control.Switch) {
			surface(standardLook())
			val on = motion.on.value
			val lit = on.coerceIn(0.0, 1.0)
			val trackX = right - VALUE_INSET - TRACK_WIDTH
			val trackY = box.y + (box.height - TRACK_HEIGHT) / 2
			val track = Motion.mix(Theme.disabled, if (box.enabled) Theme.violet else unboundBorder, lit)
			renderer.drawRoundedRectangle(trackX, trackY, TRACK_WIDTH, TRACK_HEIGHT, TRACK_HEIGHT / 2, track)
			val x = trackX + MOON_INSET + MOON_RADIUS + MOON_TRAVEL * on
			val y = trackY + TRACK_HEIGHT / 2
			val moon = if (box.enabled) Motion.mix(crescentLit, Theme.text, lit) else disabledText
			moon(x, y, MOON_RADIUS, Motion.mix(CRESCENT, FULL, lit), moon, Theme.surface)
			if (lit > 0.0 && box.enabled) {
				renderer.drawDiscs(
					craters.map { spot ->
						GuiRenderer.Disc(
							x + spot.x * MOON_RADIUS, y + spot.y * MOON_RADIUS, spot.radius * MOON_RADIUS, fade(crater, lit),
						)
					},
				)
			}
			val label = fit(control.label, VALUE_SCALE, trackX - VALUE_GAP - box.x - VALUE_INSET)
			text(label, box.x + VALUE_INSET, box.y + box.height / 2, textColor)
		}

		private fun cycle(control: Control.Cycle) {
			surface(standardLook())
			val marked = control.count in 2..MOST_MARKS
			if (marked) {
				val width = (box.width - VALUE_INSET * 2 - MARKS_GAP * (control.count - 1)) / control.count
				repeat(control.count) { index ->
					renderer.drawRoundedRectangle(
						box.x + VALUE_INSET + index * (width + MARKS_GAP), bottom - MARKS_BOTTOM - BAR_HEIGHT,
						width, BAR_HEIGHT, BAR_HEIGHT / 2,
						if (index == control.index) valueColor else Theme.disabled,
					)
				}
			}
			value(control.label, control.value, if (marked) VALUE_LIFT else 0.0)
		}

		private fun slider(control: Control.Slider) {
			val look = standardLook()
			surface(look)
			val left = box.x + VALUE_INSET
			val width = box.width - VALUE_INSET * 2
			val top = bottom - BAR_BOTTOM - BAR_HEIGHT
			val middle = top + BAR_HEIGHT / 2
			val ratio = if (control.ratio.isFinite()) control.ratio.coerceIn(0.0, 1.0) else 0.0
			if (control.steps in 1..MOST_NOTCHES) {
				for (step in 0..control.steps) {
					renderer.drawRectangle(
						left + width * step / control.steps - 0.5, middle - NOTCH_HEIGHT / 2, 1.0, NOTCH_HEIGHT, notch,
					)
				}
			}
			renderer.drawRoundedRectangle(left, top, width, BAR_HEIGHT, BAR_HEIGHT / 2, Theme.disabled)
			renderer.drawRoundedRectangle(left, top, width * ratio, BAR_HEIGHT, BAR_HEIGHT / 2, valueColor)
			val grip = if (box.enabled) Motion.mix(Theme.accent, Theme.moon, motion.grip.value) else disabledText
			disc(left + width * ratio, middle, GRIP_RADIUS + GRIP_HALO, look.fill)
			disc(left + width * ratio, middle, GRIP_RADIUS, grip)
			value(control.label, control.value, VALUE_LIFT)
		}

		private fun keycap(control: Control.Keycap) {
			val standard = standardLook()
			val look =
				when (control.state) {
					KeycapState.BOUND -> standard
					KeycapState.LISTENING -> Look(listeningFill, Theme.moon, Theme.moon)
					KeycapState.CONFLICT -> Look(Theme.dangerFill, conflictBorder, Theme.danger)
					KeycapState.UNBOUND ->
						Look(Motion.mix(Theme.ink, Theme.surface, hover), Motion.mix(unboundBorder, hoverBorder, hover), Theme.muted)
				}
			if (control.state == KeycapState.UNBOUND) {
				surface(look)
				centred(NOT_BOUND, box.height, look.ink, 0.0)
				return
			}
			focusRing()
			val cap = box.height - LIP
			val lip = if (control.state == KeycapState.BOUND) Theme.disabled else look.border
			renderer.drawRoundedRectangle(box.x, box.y, box.width, box.height, Theme.CONTROL_RADIUS, lip)
			renderer.drawRoundedRectangle(box.x, box.y, box.width, cap, Theme.CONTROL_RADIUS, look.border)
			renderer.drawRoundedRectangle(
				box.x + Theme.STROKE, box.y + Theme.STROKE, box.width - Theme.STROKE * 2, cap - Theme.STROKE,
				Theme.CONTROL_RADIUS - Theme.STROKE, look.fill,
			)
			if (control.state != KeycapState.LISTENING) {
				centred(control.label, cap, look.ink, 0.0)
				return
			}
			val moonWidth = LISTENING_MOON * 2 + LISTENING_GAP
			val left = centred(PRESS_A_KEY, cap, look.ink, moonWidth)
			moon(
				left + LISTENING_MOON, box.y + cap / 2 + drop, LISTENING_MOON, CRESCENT,
				fade(Theme.moon, pulse()), fade(listeningShade, pulse()),
			)
		}

		private fun check(control: Control.Check) {
			val top = box.y + (box.height - CHECK_SIZE) / 2
			if (box.focused) ring(box.x, top, CHECK_SIZE, CHECK_SIZE, CHECK_RADIUS)
			val fill =
				when {
					control.checked && box.enabled -> Motion.mix(Theme.accent, accentHover, hover)
					control.checked -> Theme.disabled
					box.enabled -> Motion.mix(Theme.control, Theme.hover, hover)
					else -> Theme.surface
				}
			val border =
				when {
					control.checked -> fill
					box.enabled -> Motion.mix(notch, Theme.accent, hover)
					else -> disabledBorder
				}
			renderer.surface(box.x, top, CHECK_SIZE, CHECK_SIZE, CHECK_RADIUS, fill, border)
			if (!control.checked) return
			val inset = (CHECK_SIZE - CHECK_GLYPH) / 2
			Glyphs.draw(
				renderer, GlyphShape.CHECK, box.x + inset, top + inset, CHECK_GLYPH,
				if (box.enabled) Theme.accentInk else disabledText,
			)
		}

		private fun field() {
			val border = if (box.focused) Theme.accent else if (box.enabled) Theme.border else disabledBorder
			renderer.surface(box.x, box.y, box.width, box.height, Theme.CONTROL_RADIUS, Theme.ink, border)
		}

		private val textColor: Color
			get() = if (box.enabled) Theme.text else disabledText

		private val valueColor: Color
			get() = if (box.enabled) Theme.accent else disabledText

		private fun standardLook(): Look {
			if (!box.enabled) return Look(Theme.surface, disabledBorder, disabledText)
			val border = if (box.focused) Theme.accent else Motion.mix(Theme.border, hoverBorder, hover)
			val fill = if (box.pressed) Theme.surface else Motion.mix(Theme.control, Theme.hover, hover)
			return Look(fill, border, Theme.text)
		}

		private fun pushLook(role: ControlRole): Look {
			if (!box.enabled) return standardLook()
			return when (role) {
				ControlRole.STANDARD -> standardLook()
				ControlRole.PRIMARY -> {
					val fill = Motion.mix(Theme.accent, accentHover, hover)
					Look(fill, fill, Theme.accentInk)
				}
				ControlRole.DANGER ->
					Look(
						Motion.mix(Theme.dangerFill, Theme.danger, hover),
						Motion.mix(Theme.dangerBorder, Theme.danger, hover),
						Motion.mix(Theme.danger, dangerInk, hover),
					)
			}
		}

		private fun surface(look: Look) {
			focusRing()
			renderer.surface(box.x, box.y, box.width, box.height, Theme.CONTROL_RADIUS, look.fill, look.border)
		}

		private fun focusRing() {
			if (box.focused) ring(box.x, box.y, box.width, box.height, Theme.CONTROL_RADIUS)
		}

		private fun ring(x: Double, y: Double, width: Double, height: Double, radius: Double) {
			val corners =
				listOf(
					Triple(x + width - radius, y + radius, -90),
					Triple(x + width - radius, y + height - radius, 0),
					Triple(x + radius, y + height - radius, 90),
					Triple(x + radius, y + radius, 180),
				)
			val points =
				corners.flatMap { (cornerX, cornerY, start) ->
					(0..RING_STEPS).flatMap { step ->
						val angle = Math.toRadians(start + 90.0 * step / RING_STEPS)
						listOf(radius + 1.0, radius + 2.0).map { cornerX + cos(angle) * it to cornerY + sin(angle) * it }
					}
				}
			renderer.drawTriangleStrip(points + points.take(2), Theme.accent)
		}

		private fun value(name: String, value: String, lift: Double) {
			val middle = box.y + box.height / 2 - lift
			val space = box.width - VALUE_INSET * 2
			val shown = fit(value, VALUE_SCALE, space)
			val label = fit(name, VALUE_SCALE, space - if (value.isEmpty()) 0.0 else shown.width + VALUE_GAP)
			text(label, box.x + VALUE_INSET, middle, textColor)
			text(shown, right - VALUE_INSET - shown.width, middle, valueColor)
		}

		private fun centred(label: String, height: Double, color: Color, leading: Double): Double {
			val fitted = fit(label, VALUE_SCALE, box.width - PUSH_PADDING * 2 - leading)
			val left = box.x + (box.width - leading - fitted.width) / 2
			text(fitted, left + leading, box.y + height / 2 + drop, color)
			return left
		}

		private fun fit(text: String, scale: Double, space: Double): Fitted {
			val natural = renderer.stringWidth(text)
			if (natural * scale <= space) return Fitted(text, scale, natural * scale)
			val shrunk = (space / natural).coerceAtLeast(scale * SMALLEST_SHRINK)
			val shown = renderer.fitText(text, space.coerceAtLeast(0.0) / shrunk)
			return Fitted(shown, shrunk, renderer.stringWidth(shown) * shrunk)
		}

		private fun text(label: Fitted, x: Double, middle: Double, color: Color) {
			renderer.drawString(
				label.text, x, middle - renderer.fontHeight * label.scale / 2, label.scale, label.scale, color,
			)
		}

		private fun disc(x: Double, y: Double, radius: Double, color: Color) =
			renderer.drawDiscs(listOf(GuiRenderer.Disc(x, y, radius, color)))

		private fun moon(x: Double, y: Double, radius: Double, terminator: Double, lit: Color, shade: Color) {
			if (terminator > FULL) renderer.drawTriangleStrip(moonSide(x, y, radius, FULL, terminator), shade)
			renderer.drawTriangleStrip(moonSide(x, y, radius, terminator, 1.0), lit)
		}

		private fun moonSide(x: Double, y: Double, radius: Double, from: Double, to: Double) =
			(0..MOON_ROWS).flatMap { row ->
				val angle = PI * (row.toDouble() / MOON_ROWS - 0.5)
				val edge = cos(angle) * radius
				val rowY = y + sin(angle) * radius
				listOf(x + from * edge to rowY, x + to * edge to rowY)
			}

		private fun pulse(): Double {
			if (Motion.reduced) return 1.0
			val turn = Motion.now() / 1_000_000.0 % PULSE_MILLIS / PULSE_MILLIS
			return 1.0 - PULSE_DEPTH * (1 - cos(turn * PI * 2)) / 2
		}

		private fun fade(color: Color, amount: Double) =
			Color(color.red, color.green, color.blue, (color.alpha * amount).roundToInt())
	}

	private const val PRESS_A_KEY = "Press a key"
	private const val NOT_BOUND = "Not bound"
}
