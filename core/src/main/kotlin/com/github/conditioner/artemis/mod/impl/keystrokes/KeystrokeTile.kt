package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.platform.Keybind
import com.github.conditioner.artemis.ui.render.Canvas
import java.awt.Color

internal class KeystrokeTile(private val tile: KeystrokesLayout.Tile, private val fade: KeyFade) {
	fun draw(hud: KeystrokesHud, canvas: Canvas) {
		val position = hud.position.value
		fun color(style: ColorStyle): Color =
			style.resolve(tile.x + position.absoluteX(hud), tile.y + position.absoluteY(hud))
		val background = blend(color(hud.background), color(hud.backgroundPress), fade.background)
		val foreground = blend(color(hud.key), color(hud.keyPress), fade.text)
		val radius = hud.keyRadius.value.coerceIn(0.0, minOf(tile.width, tile.height) / 2)
		canvas.rectangle(0.0, 0.0, tile.width, tile.height, background, radius)
		if (tile.key == Keybind.JUMP) {
			val width = hud.spaceLineWidth.value.coerceIn(1.0, tile.width)
			val thickness = hud.spaceLineThickness.value.coerceIn(0.5, tile.height)
			canvas.rectangle((tile.width - width) / 2, (tile.height - thickness) / 2, width, thickness, foreground)
		} else {
			val font = ArtemisClient.platform.font
			fun text(label: String, scale: Double, y: Double) {
				canvas.text(label, (tile.width - canvas.textWidth(label, scale)) / 2, y, foreground, scale)
			}
			val label =
				if (hud.arrows.value)
					when (tile.key) {
						Keybind.FORWARD -> "▲"
						Keybind.LEFT -> "◀"
						Keybind.BACK -> "▼"
						Keybind.RIGHT -> "▶"
						else -> KeyBindingAccess.label(tile.key)
					}
				else KeyBindingAccess.label(tile.key)
			val mouse =
				tile.key == Keybind.ATTACK ||
					tile.key == Keybind.USE
			val cps = if (hud.showPreview) 0 else KeystrokesInput.cps(tile.key)
			when (if (mouse) hud.clickCounter.value else KeystrokesHud.ClickCounter.NONE) {
				KeystrokesHud.ClickCounter.SMALL -> {
					val top = (tile.height - font.fontHeight * (1.0 + COUNTER_SIZE)) / 2
					text(label, 1.0, top)
					text("$cps CPS", COUNTER_SIZE, top + font.fontHeight)
				}
				KeystrokesHud.ClickCounter.LARGE ->
					text(
						if (cps > 0) cps.toString() else label,
						1.0,
						(tile.height - font.fontHeight) / 2,
					)
				KeystrokesHud.ClickCounter.ONLY -> text(cps.toString(), 1.0, (tile.height - font.fontHeight) / 2)
				KeystrokesHud.ClickCounter.NONE -> text(label, 1.0, (tile.height - font.fontHeight) / 2)
			}
		}
	}

	companion object {
		private const val COUNTER_SIZE = 0.7

		internal fun blend(from: Color, to: Color, progress: Double): Color {
			val t = progress.coerceIn(0.0, 1.0)
			fun channel(a: Int, b: Int) = (a + (b - a) * t).toInt().coerceIn(0, 255)
			return Color(
				channel(from.red, to.red),
				channel(from.green, to.green),
				channel(from.blue, to.blue),
				channel(from.alpha, to.alpha),
			)
		}
	}
}
