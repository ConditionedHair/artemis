package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import java.awt.Color

internal class KeystrokeTile(private val tile: KeystrokesLayout.Tile, private val fade: KeyFade) {
    fun buildContent(hud: KeystrokesHud, group: ElementGroup) {
        val settings = hud.settings
        val position = settings.get("position", ScreenPosition::class.java)
        fun color(prefix: String): Color =
            if (settings.getBoolean("${prefix}chroma"))
                HudElements.chroma(
                    tile.x + position.getAbsoluteX(hud),
                    tile.y + position.getAbsoluteY(hud),
                    settings.getInt("${prefix}alpha"),
                    4000,
                )
            else
                HudElements.withAlpha(
                    settings.get("${prefix}color", Color::class.java),
                    settings.getInt("${prefix}alpha"),
                )
        val background = blend(color("background"), color("backgroundpress"), fade.background)
        val foreground = blend(color("key"), color("keypress"), fade.text)
        val keyGroup = ElementGroup("key-${tile.key}", tile.x, tile.y, 1.0, 1.0, Color.WHITE)
        val radius =
            settings.getDouble("keyradius").coerceIn(0.0, minOf(tile.width, tile.height) / 2)
        keyGroup.addChild(
            if (radius == 0.0) RectangleElement("bg", 0.0, 0.0, tile.width, tile.height, background)
            else
                RoundedRectangleElement("bg", 0.0, 0.0, tile.width, tile.height, radius, background)
        )
        if (tile.key == KeyBindingAccess.Keybind.JUMP) {
            val width = settings.getDouble("spacelinewidth").coerceIn(1.0, tile.width)
            val thickness = settings.getDouble("spacelinethickness").coerceIn(0.5, tile.height)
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
                if (settings.getInt("arrows") == 1)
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
            when (if (mouse) settings.getInt("cpsmode") else 0) {
                1 -> {
                    val top = (tile.height - font.fontHeight * 1.5 - 1.0) / 2
                    text(label, 1.0, top)
                    text("$cps CPS", 0.5, top + font.fontHeight + 1.0)
                }
                2 ->
                    text(
                        if (cps > 0) cps.toString() else label,
                        1.0,
                        (tile.height - font.fontHeight) / 2,
                    )
                3 -> text(cps.toString(), 1.0, (tile.height - font.fontHeight) / 2)
                else -> text(label, 1.0, (tile.height - font.fontHeight) / 2)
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
