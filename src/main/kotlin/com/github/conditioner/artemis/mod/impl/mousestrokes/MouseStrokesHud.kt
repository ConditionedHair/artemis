package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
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
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.hypot

/** Original Artemis implementation of the Mouse Strokes HUD concept popularised by EvergreenHUD. */
class MouseStrokesHud : HudMod(defaults(), sections()), ModDescriptor {
	private val motion = MouseStrokesState()
	private var now = 0L

	private fun updateMotion() {
		now = System.nanoTime()
		if (showPreview) {
			motion.reset()
			return
		}
		val raw = settings.getInt("rawinput") == 1
		val sample = MouseMotionAccess.sample(raw)
		if (sample == null) motion.reset()
		else motion.update(now, sample.source, sample.yaw, sample.pitch, raw,
			settings.getDouble("sensitivity"), settings.getDouble("range"), settings.getDouble("snakems"))
	}

	override fun buildContent(group: ElementGroup) {
		updateMotion()
		HudElements.addBackground(this, group)
		group.addChild(object : DrawableElement("motion", 0.0, 0.0, 1.0, 1.0, Color.WHITE) {
			override val width get() = this@MouseStrokesHud.width
			override val height get() = this@MouseStrokesHud.height

			override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
				val snake = settings.getInt("mode") == 1
				val radius = width * settings.getDouble(if (snake) "thickness" else "dotradius") / (if (snake) 200 else 100)
				val headRadius = width * settings.getDouble("headradius") / 100
				val inset = if (snake && settings.getInt("snakehead") == 1) maxOf(radius, headRadius) else radius
				val usable = (width / 2 - inset).coerceAtLeast(0.0)
				val discs = ArrayList<GuiRenderer.Disc>()
				fun dot(x: Double, y: Double, r: Double, paint: Color) {
					val multiplied = com.github.conditioner.artemis.util.ColorMath.multiply(color, paint)
					if (multiplied.alpha == 0) return
					discs.add(GuiRenderer.Disc(left + width / 2 * xScale + x * usable * xScale,
						top + height / 2 * yScale + y * usable * yScale, r * xScale, multiplied))
				}
				val foreground = paint("stroke")
				val points = if (showPreview) preview else motion.points
				if (snake) {
					val lifetime = settings.getDouble("snakems").coerceIn(100.0, 3000.0) * 1_000_000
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
				else if (settings.getInt("snakehead") == 1) dot(x, y, headRadius, paint("head"))
				if (settings.getInt("middledot") == 1) dot(0.0, 0.0, width * settings.getDouble("middleradius") / 100, paint("middle"))
				ScreenController.renderer.drawDiscs(discs)
			}
		})
	}

	private fun paint(prefix: String): Color =
		if (settings.getBoolean(prefix + "chroma")) HudElements.chroma(0.0, 0.0, settings.getInt(prefix + "alpha"), 4000)
		else HudElements.withAlpha(settings.get(prefix + "color", Color::class.java), settings.getInt(prefix + "alpha"))

	override val width get() = settings.getDouble("size").coerceIn(16.0, 128.0)
	override val height get() = width
	override val displayName = "Mouse Strokes"
	override val id = "MouseStrokesDisplay"
	override val supportedVersions get() = arrayOf("1.8.9")

	companion object {
		internal const val MAX_TRAIL_DISCS = 512

		internal fun trailSteps(a: MouseStrokesState.Point, b: MouseStrokesState.Point, usable: Double, radius: Double, segments: Int): Int =
			ceil(hypot(b.x - a.x, b.y - a.y) * usable / maxOf(0.5, radius * 0.75)).toInt()
				.coerceIn(1, (MAX_TRAIL_DISCS / segments.coerceAtLeast(1)).coerceAtLeast(1))

		private val preview = listOf(
			MouseStrokesState.Point(-0.5, 0.25, 0), MouseStrokesState.Point(-0.3, -0.2, 0),
			MouseStrokesState.Point(0.0, -0.45, 0), MouseStrokesState.Point(0.3, -0.35, 0),
			MouseStrokesState.Point(0.45, -0.15, 0),
		)

		private fun defaults(): Map<String, Any> = buildMap {
			put("mode", 0)
			put("rawinput", 0)
			put("middledot", 1)
			put("snakehead", 1)
			put("size", 48.0)
			put("sensitivity", 1.0)
			put("range", 60.0)
			put("snakems", 750.0)
			put("dotradius", 9.0)
			put("middleradius", 5.0)
			put("thickness", 5.0)
			put("headradius", 4.5)
			for ((prefix, color, alpha) in listOf(
				Triple("background", Color.BLACK, 128), Triple("stroke", Color.WHITE, 255),
				Triple("middle", Color(255, 85, 85), 255), Triple("head", Color(85, 255, 255), 255),
			)) {
				put(prefix + "color", color)
				put(prefix + "alpha", alpha)
				put(prefix + "chroma", false)
			}
		}

		private fun sections() = listOf(
			SettingsGroup(8.0,
				ChoiceSettingControl("Style", 20.0, "mode", "Dot", "Snake"),
				BooleanSettingControl("Raw Mouse Input", "rawinput"),
				BooleanSettingControl("Draw Middle Dot", "middledot"),
				BooleanSettingControl("Draw Snake Head", "snakehead"),
				SliderSettingControl("HUD Size", "size", 16.0, 128.0),
				SliderSettingControl("Sensitivity", "sensitivity", 0.1, 5.0),
				SliderSettingControl("Movement Range", "range", 10.0, 200.0),
				SliderSettingControl("Snake Length (ms)", "snakems", 100.0, 3000.0),
			),
			SettingsGroup(8.0,
				SliderSettingControl("Dot Radius (%)", "dotradius", 1.0, 30.0),
				SliderSettingControl("Middle Dot Radius (%)", "middleradius", 1.0, 30.0),
				SliderSettingControl("Snake Thickness (%)", "thickness", 1.0, 30.0),
				SliderSettingControl("Snake Head Radius (%)", "headradius", 1.0, 30.0),
				SliderSettingControl("Background Radius", "backgroundradius", 0.0, 16.0),
				ColorSettingControl("Background", "backgroundcolor", "backgroundalpha", "backgroundchroma"),
				ColorSettingControl("Dot / Snake", "strokecolor", "strokealpha", "strokechroma"),
				ColorSettingControl("Middle Dot", "middlecolor", "middlealpha", "middlechroma"),
				ColorSettingControl("Snake Head", "headcolor", "headalpha", "headchroma"),
			),
		)
	}
}
