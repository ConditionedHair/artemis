package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import java.awt.Color

internal class KeystrokeTile(private val tile: KeystrokesLayout.Tile, private val fade: KeyFade) {
	fun buildContent(hud: KeystrokesHud, group: ElementGroup) {
		val position = hud.position.value
		fun color(style: ColorStyle): Color =
			style.resolve(tile.x + position.getAbsoluteX(hud), tile.y + position.getAbsoluteY(hud))
		val background = blend(color(hud.background), color(hud.backgroundPress), fade.background)
		val foreground = blend(color(hud.key), color(hud.keyPress), fade.text)
		val keyGroup = ElementGroup("key-${tile.key}", tile.x, tile.y, 1.0, 1.0, Color.WHITE)
		val radius =
			hud.keyRadius.value.coerceIn(0.0, minOf(tile.width, tile.height) / 2)
		keyGroup.addChild(
			if (radius == 0.0) RectangleElement("bg", 0.0, 0.0, tile.width, tile.height, background)
			else
				RoundedRectangleElement("bg", 0.0, 0.0, tile.width, tile.height, radius, background)
		)
		if (tile.key == KeyBindingAccess.Keybind.JUMP) {
			val width = hud.spaceLineWidth.value.coerceIn(1.0, tile.width)
			val thickness = hud.spaceLineThickness.value.coerceIn(0.5, tile.height)
			keyGroup.addChild(
				RectangleElement(
					"space",
					(tile.width - width) / 2,
					(tile.height - thickness) / 2,
					width,
					thickness,
					foreground,
				)
			)
		} else {
			val font = ArtemisClient.platform.font
			fun text(label: String, scale: Double, y: Double) {
				keyGroup.addChild(
					TextElement(
						"label",
						label,
						(tile.width - font.getStringWidth(label) * scale) / 2,
						y,
						scale,
						scale,
						foreground,
					)
				)
			}
			val label =
				if (hud.arrows.value)
					when (tile.key) {
						KeyBindingAccess.Keybind.FORWARD -> "▲"
						KeyBindingAccess.Keybind.LEFT -> "◀"
						KeyBindingAccess.Keybind.BACK -> "▼"
						KeyBindingAccess.Keybind.RIGHT -> "▶"
						else -> KeyBindingAccess.label(tile.key)
					}
				else KeyBindingAccess.label(tile.key)
			val mouse =
				tile.key == KeyBindingAccess.Keybind.ATTACK ||
					tile.key == KeyBindingAccess.Keybind.USE
			val cps = if (hud.showPreview) 0 else KeystrokesInput.cps(tile.key)
			when (if (mouse) hud.clickCounter.value else KeystrokesHud.ClickCounter.NONE) {
				KeystrokesHud.ClickCounter.SMALL -> {
					val top = (tile.height - font.fontHeight * 1.5 - 1.0) / 2
					text(label, 1.0, top)
					text("$cps CPS", 0.5, top + font.fontHeight + 1.0)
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
		group.addChild(keyGroup)
	}

	companion object {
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
