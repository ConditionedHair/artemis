package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.PlatformInput
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.hypot

/** Original Artemis implementation of the Mouse Strokes HUD concept popularised by EvergreenHUD. */
class MouseStrokesHud : HudMod(), ModDescriptor by Companion {
	enum class Style(override val label: String) : Labeled {
		DOT("Dot"),
		SNAKE("Snake"),
	}

	val style = settings.choice("mode", Style.DOT)
	val rawInput = settings.booleanAsInt("rawInput", false)
	val middleDot = settings.booleanAsInt("middleDot", true)
	val snakeHead = settings.booleanAsInt("snakeHead", true)
	val size = settings.double("size", 48.0)
	val sensitivity = settings.double("sensitivity", 1.0)
	val range = settings.double("range", 60.0)
	val snakeMillis = settings.double("snakeMs", 750.0)
	val dotRadius = settings.double("dotRadius", 9.0)
	val middleRadius = settings.double("middleRadius", 5.0)
	val thickness = settings.double("thickness", 5.0)
	val headRadius = settings.double("headRadius", 4.5)
	val stroke = settings.colorStyle("stroke", Color.WHITE)
	val middle = settings.colorStyle("middle", Color(255, 85, 85))
	val head = settings.colorStyle("head", Color(85, 255, 255))

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				ChoiceSettingControl("Style", 20.0, style),
				BooleanSettingControl("Raw Mouse Input", rawInput),
				BooleanSettingControl("Draw Middle Dot", middleDot),
				BooleanSettingControl("Draw Snake Head", snakeHead),
				SliderSettingControl("HUD Size", size, 16.0, 128.0),
				SliderSettingControl("Sensitivity", sensitivity, 0.1, 5.0),
				SliderSettingControl("Movement Range", range, 10.0, 200.0),
				SliderSettingControl("Snake Length (ms)", snakeMillis, 100.0, 3000.0),
			),
			SettingsGroup(
				8.0,
				SliderSettingControl("Dot Radius (%)", dotRadius, 1.0, 30.0),
				SliderSettingControl("Middle Dot Radius (%)", middleRadius, 1.0, 30.0),
				SliderSettingControl("Snake Thickness (%)", thickness, 1.0, 30.0),
				SliderSettingControl("Snake Head Radius (%)", headRadius, 1.0, 30.0),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Background", background),
				ColorSettingControl("Dot / Snake", stroke),
				ColorSettingControl("Middle Dot", middle),
				ColorSettingControl("Snake Head", head),
			),
		)

	private val motion = MouseStrokesState()
	private var now = 0L

	private fun updateMotion() {
		now = System.nanoTime()
		if (showPreview) {
			motion.reset()
			return
		}
		val raw = rawInput.value
		val sample = PlatformInput.current.sampleMouseMotion(raw)
		if (sample == null) motion.reset()
		else motion.update(now, sample.source, sample.yaw, sample.pitch, raw,
			sensitivity.value, range.value, snakeMillis.value)
	}

	override fun buildContent(group: ElementGroup) {
		updateMotion()
		HudElements.addBackground(this, group)
		group.addChild(object : DrawableElement("motion", 0.0, 0.0, 1.0, 1.0, Color.WHITE) {
			override val width get() = this@MouseStrokesHud.width
			override val height get() = this@MouseStrokesHud.height

			override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
				val snake = style.value == Style.SNAKE
				val radius = width * (if (snake) thickness else dotRadius).value / (if (snake) 200 else 100)
				val headRadius = width * this@MouseStrokesHud.headRadius.value / 100
				val inset = if (snake && snakeHead.value) maxOf(radius, headRadius) else radius
				val usable = (width / 2 - inset).coerceAtLeast(0.0)
				val discs = ArrayList<GuiRenderer.Disc>()
				fun dot(x: Double, y: Double, r: Double, paint: Color) {
					val multiplied = com.github.conditioner.artemis.util.ColorMath.multiply(color, paint)
					if (multiplied.alpha == 0) return
					discs.add(GuiRenderer.Disc(left + width / 2 * xScale + x * usable * xScale,
						top + height / 2 * yScale + y * usable * yScale, r * xScale, multiplied))
				}
				val foreground = stroke.resolve()
				val points = if (showPreview) preview else motion.points
				if (snake) {
					val lifetime = snakeMillis.value.coerceIn(100.0, 3000.0) * 1_000_000
					for (i in 1 until points.size) {
						val a = points[i - 1]
						val b = points[i]
						val steps = trailSteps(a, b, usable, radius, points.size - 1)
						for (step in 0 until steps) {
							val t = step.toDouble() / steps
							val opacity = if (showPreview) (i + t) / points.size else
								(1.0 - (now - a.time - (b.time - a.time) * t) / lifetime).coerceIn(0.0, 1.0)
							dot(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, radius,
								HudElements.withAlpha(foreground, (foreground.alpha * opacity).toInt()))
						}
					}
				}
				val x = if (showPreview) preview.last().x else motion.x
				val y = if (showPreview) preview.last().y else motion.y
				if (!snake) dot(x, y, radius, foreground)
				else if (snakeHead.value) dot(x, y, headRadius, head.resolve())
				if (middleDot.value) dot(0.0, 0.0, width * middleRadius.value / 100, middle.resolve())
				ScreenController.renderer.drawDiscs(discs)
			}
		})
	}

	override val width get() = size.value.coerceIn(16.0, 128.0)
	override val height get() = width


	companion object : ModDescriptor {
		override val displayName = "Mouse Strokes"
		override val description get() = "Traces recent mouse movement."
		override val id = "MouseStrokesDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		internal const val MAX_TRAIL_DISCS = 512

		internal fun trailSteps(a: MouseStrokesState.Point, b: MouseStrokesState.Point, usable: Double, radius: Double, segments: Int): Int =
			ceil(hypot(b.x - a.x, b.y - a.y) * usable / maxOf(0.5, radius * 0.75)).toInt()
				.coerceIn(1, (MAX_TRAIL_DISCS / segments.coerceAtLeast(1)).coerceAtLeast(1))

		private val preview = listOf(
			MouseStrokesState.Point(-0.5, 0.25, 0), MouseStrokesState.Point(-0.3, -0.2, 0),
			MouseStrokesState.Point(0.0, -0.45, 0), MouseStrokesState.Point(0.3, -0.35, 0),
			MouseStrokesState.Point(0.45, -0.15, 0),
		)
	}
}
