package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.MenuSprite
import net.minecraft.client.gui.components.AbstractScrollArea
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Checkbox
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.components.LockIconButton
import net.minecraft.client.gui.components.SpriteIconButton
import net.minecraft.client.gui.components.TabButton
import net.minecraft.client.gui.screens.inventory.PageButton
import net.minecraft.resources.ResourceLocation

internal object Minecraft12110Widgets {
	private val drawing = ArrayDeque<AbstractWidget>()
	private var tooltipDrawn = false

	val current: AbstractWidget?
		get() = drawing.lastOrNull()

	fun startFrame() = drawing.clear()

	fun begin(widget: Any, graphics: Any): Boolean {
		drawing.addLast(widget as AbstractWidget)
		return when (widget) {
			is LockIconButton -> Minecraft12110Controls.drawLock(widget, graphics)
			is PageButton -> Minecraft12110Controls.drawPage(widget, graphics)
			is TabButton -> Minecraft12110Controls.drawTab(widget, graphics)
			is SpriteIconButton.CenteredIcon -> Minecraft12110Controls.drawIcon(widget, graphics)
			else -> false
		}
	}

	fun end() {
		drawing.removeLastOrNull()
	}

	fun drawSprite(graphics: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int): Boolean {
		val location = sprite as ResourceLocation
		val replacement = MenuSprite[location.path] ?: return false
		if (location.namespace != ResourceLocation.DEFAULT_NAMESPACE) return false
		val area = Area(x, y, width, height)
		val widget = current
		return when (replacement) {
			MenuSprite.Checkbox -> widget is Checkbox && Minecraft12110Controls.drawCheckbox(widget, graphics, area)
			MenuSprite.Field -> widget is EditBox && Minecraft12110Controls.drawField(widget, graphics, area)
			MenuSprite.ScrollTrack -> widget is AbstractScrollArea && Minecraft12110Lists.drawScrollTrack(graphics, area)
			MenuSprite.ScrollThumb -> widget is AbstractScrollArea && Minecraft12110Lists.drawScrollThumb(widget, graphics, area)
			is MenuSprite.Arrow -> Minecraft12110Lists.drawArrow(graphics, replacement, area)
			is MenuSprite.Ping -> Minecraft12110Lists.drawPing(graphics, replacement, area)
			MenuSprite.TooltipPanel -> Minecraft12110Lists.drawTooltip(graphics, area).also { tooltipDrawn = it }
			MenuSprite.TooltipFrame -> tooltipDrawn.also { tooltipDrawn = false }
		}
	}
}
