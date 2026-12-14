package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Renderer
import com.github.conditioner.artemis.ui.chrome.MenuFontMetrics
import com.github.conditioner.artemis.ui.chrome.NativeButtonTheme
import com.github.conditioner.artemis.ui.render.GuiRenderer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.resources.I18n

/** Native IDs, hit testing and actions remain unchanged. Captions are hover labels only. */
internal class NativeMenuIconButton(original: GuiButton, private val icon: NativeMenuUtilityIcon) :
	GuiButton(original.id, original.xPosition, original.yPosition, 32, 32, original.displayString) {
	init {
		enabled = original.enabled
		visible = original.visible
		if (icon == NativeMenuUtilityIcon.LANGUAGE && displayString.isEmpty()) displayString = I18n.format("options.language")
	}

	override fun drawButton(mc: Minecraft, mouseX: Int, mouseY: Int) {
		if (!visible) return
		hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width && mouseY < yPosition + height
		val renderer = menuRenderer
		NativeMenuUtilityIcons.draw(renderer, icon, xPosition, yPosition, width, height, enabled, hovered)
		if (hovered) {
			val font = if (MenuFontMetrics.supports(displayString)) renderer else baseRenderer
			val scale = 0.7
			val labelWidth = font.getStringWidth(displayString) * scale
			val screenWidth = mc.currentScreen?.width ?: (xPosition + width)
			val left = (xPosition + (width - labelWidth) / 2).coerceIn(2.0, (screenWidth - labelWidth - 2).coerceAtLeast(2.0))
			val top = (yPosition - font.fontHeight * scale - 6).coerceAtLeast(2.0)
			val colors = NativeButtonTheme.colors(enabled, false)
			font.drawRoundedRectangle(left - 3, top - 2, labelWidth + 6, font.fontHeight * scale + 4, 2.0, colors.surface)
			font.drawString(displayString, left, top, scale, scale, colors.text)
		}
	}

	companion object {
		private val baseRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }
		private val menuRenderer: GuiRenderer get() = baseRenderer.menuRenderer
	}
}

internal enum class NativeMenuUtilityIcon(val buttonId: Int) {
	OPTIONS(0), LANGUAGE(5), QUIT(4);

	companion object {
		fun forButton(id: Int): NativeMenuUtilityIcon? = entries.firstOrNull { it.buttonId == id }
	}
}

/** Vector glyphs stay sharp without waiting for another texture upload. */
internal object NativeMenuUtilityIcons {
	fun draw(renderer: GuiRenderer, icon: NativeMenuUtilityIcon, x: Int, y: Int, width: Int, height: Int, enabled: Boolean, hovered: Boolean) {
		NativeButtonTheme.draw(renderer, "", x, y, width, height, enabled, hovered)
		val color = NativeButtonTheme.colors(enabled, hovered).text
		val size = minOf(width, height) * 0.48
		if (size <= 0) return
		val left = x + (width - size) / 2
		val top = y + (height - size) / 2
		val stroke = (size / 10).coerceAtLeast(0.5)
		val cx = left + size / 2
		val cy = top + size / 2
		when (icon) {
			NativeMenuUtilityIcon.OPTIONS -> {
				for (row in 0..2) {
					val lineY = top + size * (0.18 + row * 0.32)
					val knobX = left + size * if (row == 1) 0.68 else 0.32
					renderer.drawRectangle(left, lineY - stroke / 2, size, stroke, color)
					renderer.drawRoundedRectangle(knobX - stroke, lineY - stroke * 1.6, stroke * 2, stroke * 3.2, stroke / 2, color)
				}
			}
			NativeMenuUtilityIcon.LANGUAGE -> {
				renderer.drawHollowArc(cx, cy, size / 2, 0, 360, stroke, color)
				renderer.drawRectangle(left, cy - stroke / 2, size, stroke, color)
				renderer.drawRectangle(cx - stroke / 2, top, stroke, size, color)
				for (offset in listOf(-0.23, 0.23)) {
					renderer.drawRectangle(left + size * 0.1, cy + size * offset - stroke / 2, size * 0.8, stroke * 0.7, color)
				}
			}
			NativeMenuUtilityIcon.QUIT -> {
				renderer.drawHollowArc(cx, cy + stroke / 2, size * 0.43, 40, 320, stroke, color)
				renderer.drawRoundedRectangle(cx - stroke / 2, top, stroke, size * 0.52, stroke / 2, color)
			}
		}
	}
}
