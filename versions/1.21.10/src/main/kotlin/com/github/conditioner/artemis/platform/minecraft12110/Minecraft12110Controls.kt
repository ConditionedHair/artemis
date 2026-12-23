package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.minecraft12110.injector.hookSymbols
import com.github.conditioner.artemis.ui.control.Control
import com.github.conditioner.artemis.ui.control.ControlBox
import com.github.conditioner.artemis.ui.control.ControlPainter
import com.github.conditioner.artemis.ui.control.ControlRole
import com.github.conditioner.artemis.ui.control.ControlStyle
import com.github.conditioner.artemis.ui.control.ControlText
import com.github.conditioner.artemis.ui.control.HoldToConfirm
import com.github.conditioner.artemis.ui.control.KeycapState
import com.github.conditioner.artemis.ui.retained.GlyphShape
import com.github.conditioner.artemis.ui.screen.ModulesButton
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.platform.cursor.CursorTypes
import java.lang.reflect.Field
import java.lang.reflect.Method
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.AbstractSliderButton
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Checkbox
import net.minecraft.client.gui.components.CycleButton
import net.minecraft.client.gui.components.LockIconButton
import net.minecraft.client.gui.components.SpriteIconButton
import net.minecraft.client.gui.components.TabButton
import net.minecraft.client.gui.components.WidgetSprites
import net.minecraft.client.gui.components.events.GuiEventListener
import net.minecraft.client.gui.screens.DemoIntroScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FontDescription
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.ARGB

internal object Minecraft12110Controls {
	private const val COMPONENTS = "net/minecraft/client/gui/components"
	private const val INT_RANGE = "net/minecraft/client/OptionInstance\$IntRangeBase"
	private const val OPTION_SLIDER = "net/minecraft/client/OptionInstance\$OptionInstanceSliderButton"
	private const val SCREENS = "net/minecraft/client/gui/screens"
	private const val SCREEN = "$SCREENS/Screen"
	private const val LISTENER = "Lnet/minecraft/client/gui/components/events/GuiEventListener;"
	private const val TRAILING_ICON_GAP = 4.0
	private const val DISABLED_TEXT = -6250336
	private const val MODULES_ROW = 24
	private const val MODULES_WIDTH = 204
	private const val MODULES_HEIGHT = 20

	private val alpha by lazy { field("$COMPONENTS/AbstractWidget", "alpha") }
	private val sliderValue by lazy { field("$COMPONENTS/AbstractSliderButton", "value") }
	private val sliderDragging by lazy { field("$COMPONENTS/AbstractSliderButton", "dragging") }
	private val optionValues by lazy { field(OPTION_SLIDER, "values") }
	private val smallest by lazy { method(INT_RANGE, "minInclusive", "()I") }
	private val largest by lazy { method(INT_RANGE, "maxInclusive", "()I") }
	private val cycleName by lazy { field("$COMPONENTS/CycleButton", "name") }
	private val cycleIndex by lazy { field("$COMPONENTS/CycleButton", "index") }
	private val cycleValues by lazy { field("$COMPONENTS/CycleButton", "values") }
	private val cycleValueOnly by lazy { field("$COMPONENTS/CycleButton", "displayOnlyValue") }
	private val iconSprites by lazy { field("$COMPONENTS/SpriteIconButton", "sprite") }
	private val iconWidth by lazy { field("$COMPONENTS/SpriteIconButton", "spriteWidth") }
	private val pageForward by lazy { field("$SCREENS/inventory/PageButton", "isForward") }
	private val addWidget by lazy { method(SCREEN, "addRenderableWidget", "($LISTENER)$LISTENER", GuiEventListener::class.java) }

	private val minecraft: Minecraft
		get() = Minecraft.getInstance()

	private var drawingKey: Keycap? = null

	private class Keycap(val key: KeyMapping, val collides: Boolean)

	fun styled(): Boolean = ControlStyle.active && minecraft.screen !is AbstractContainerScreen<*> && minecraft.screen !is DemoIntroScreen

	fun isPressed(widget: AbstractWidget): Boolean = widget.isHovered && Minecraft12110Input.isLeftHeld

	fun drawButton(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		val button = widget as AbstractButton
		val target = graphics as GuiGraphics
		val drawn =
			ControlStyle.attempt {
				val key = drawingKey
				val ownStyle = key == null && button.message.hasOwnStyle()
				val control =
					when {
						key != null -> keycap(key)
						ownStyle -> Control.Push("")
						else -> describe(button)
					}
				draw(button, target, control)
				if (ownStyle) {
					val color = ARGB.color(alpha.getFloat(button), if (button.active) -1 else DISABLED_TEXT)
					button.renderString(target, minecraft.font, color)
				}
			}
		if (drawn && button.isHovered) {
			target.requestCursor(if (button.isActive) CursorTypes.POINTING_HAND else CursorTypes.NOT_ALLOWED)
		}
		return drawn
	}

	fun drawSlider(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		val slider = widget as AbstractSliderButton
		if (slider.message.hasOwnStyle()) return false
		val target = graphics as GuiGraphics
		var dragging = false
		val drawn =
			ControlStyle.attempt {
				dragging = sliderDragging.getBoolean(slider)
				val (label, value) = ControlText.split(slider.message.string)
				draw(slider, target, Control.Slider(label, value, sliderValue.getDouble(slider), steps(slider), dragging))
			}
		if (drawn && slider.isHovered) {
			target.requestCursor(if (dragging) CursorTypes.RESIZE_EW else CursorTypes.POINTING_HAND)
		}
		return drawn
	}

	fun drawLock(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		return ControlStyle.attempt {
			val button = widget as LockIconButton
			val shape = if (button.isLocked) GlyphShape.LOCK else GlyphShape.UNLOCK
			draw(button, graphics as GuiGraphics, Control.Icon(shape, button.isLocked))
		}
	}

	fun replacesIcon(widget: Any): Boolean = styled() && iconShape(widget as SpriteIconButton) != null

	fun drawCheckbox(
		graphics: Any,
		pipeline: Any,
		sprite: Any,
		x: Int,
		y: Int,
		width: Int,
		height: Int,
		color: Int,
		widget: Any,
	) {
		val target = graphics as GuiGraphics
		val drawn =
			styled() && ControlStyle.attempt {
				val checkbox = widget as Checkbox
				draw(checkbox, target, Control.Check(checkbox.selected()), box(checkbox, x, y, width, height))
			}
		if (!drawn) target.blitSprite(pipeline as RenderPipeline, sprite as ResourceLocation, x, y, width, height, color)
	}

	fun drawKeycap(
		button: Any,
		graphics: Any,
		mouseX: Int,
		mouseY: Int,
		partialTick: Float,
		key: Any,
		collides: Boolean,
	) {
		drawingKey = Keycap(key as KeyMapping, collides)
		try {
			(button as Button).render(graphics as GuiGraphics, mouseX, mouseY, partialTick)
		} finally {
			drawingKey = null
		}
	}

	fun drawFieldWell(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		return ControlStyle.attempt {
			val field = widget as AbstractWidget
			val box = box(field, field.x, field.y, field.width, field.height)
			draw(field, graphics as GuiGraphics, Control.Field, box.copy(focused = field.isFocused))
		}
	}

	fun drawTab(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		val tab = widget as TabButton
		return ControlStyle.attempt {
			draw(tab, graphics as GuiGraphics, Control.Tab(tab.message.string, tab.isSelected))
		}
	}

	fun drawPage(widget: Any, graphics: Any): Boolean {
		if (!styled()) return false
		return ControlStyle.attempt {
			val shape = if (pageForward.getBoolean(widget)) GlyphShape.CHEVRON else GlyphShape.BACK
			draw(widget as AbstractWidget, graphics as GuiGraphics, Control.Icon(shape))
		}
	}

	fun addModulesButton(screen: Any, disconnectButton: Any?) {
		val above = disconnectButton as? Button ?: return
		val target = screen as Screen
		val top = above.y + MODULES_ROW
		if (top + MODULES_HEIGHT > target.height) return
		val button =
			Button.builder(Component.literal(ModulesButton.LABEL)) { ModulesButton.open() }
				.bounds(above.x, top, MODULES_WIDTH, MODULES_HEIGHT)
				.build()
		addWidget.invoke(target, button)
	}

	private fun draw(
		widget: AbstractWidget,
		graphics: GuiGraphics,
		control: Control,
		box: ControlBox = box(widget, widget.x, widget.y, widget.width, widget.height),
	) {
		val platform = ArtemisClient.platform as Minecraft12110Platform
		platform.render(graphics) { ControlPainter.draw(platform.renderer, widget, box, control) }
	}

	private fun box(widget: AbstractWidget, x: Int, y: Int, width: Int, height: Int) =
		ControlBox(
			x = x.toDouble(),
			y = y.toDouble(),
			width = width.toDouble(),
			height = height.toDouble(),
			hovered = widget.isHovered,
			focused = widget.isFocused && minecraft.lastInputType.isKeyboard,
			pressed = isPressed(widget),
			enabled = widget.active,
			opacity = alpha.getFloat(widget).toDouble(),
		)

	private fun describe(button: AbstractButton): Control =
		when (button) {
			is CycleButton<*> -> cycle(button)
			is SpriteIconButton.CenteredIcon -> iconShape(button)?.let { Control.Icon(it) } ?: Control.Push("")
			is SpriteIconButton.TextAndIcon -> push(button, iconWidth.getInt(button) + TRAILING_ICON_GAP)
			else ->
				if (Minecraft12110Deletion.holdsToDelete(button)) {
					HoldToConfirm.control(button, button.message.string, button.isHovered)
				} else {
					push(button)
				}
		}

	private fun cycle(button: CycleButton<*>): Control {
		if (cycleValueOnly.getBoolean(button)) return push(button)
		val name = (cycleName.get(button) as Component).string
		val value = button.value
		val wording = ControlText.split(button.message.string, name).second
		if (value is Boolean && wording == CommonComponents.optionStatus(value).string) return Control.Switch(name, value)
		val choices = (cycleValues.get(button) as CycleButton.ValueListSupplier<*>).selectedList.size
		return Control.Cycle(name, wording, cycleIndex.getInt(button), choices)
	}

	private fun push(button: AbstractButton, trailingInset: Double = 0.0): Control {
		val label = button.message.string
		val key = (button.message.contents as? TranslatableContents)?.key
		return Control.Push(
			label, if (key == null) ControlRole.STANDARD else ControlRole.of(key), trailingInset,
			branded = key == null && label == ModulesButton.LABEL,
		)
	}

	private fun keycap(cap: Keycap): Control =
		Control.Keycap(
			cap.key.translatedKeyMessage.string,
			KeycapState.of(
				listening = (minecraft.screen as? KeyBindsScreen)?.selectedKey === cap.key,
				unbound = cap.key.isUnbound,
				conflict = cap.collides,
			),
		)

	private fun iconShape(button: SpriteIconButton): GlyphShape? =
		when ((iconSprites.get(button) as WidgetSprites).enabled().path) {
			"icon/language" -> GlyphShape.GLOBE
			"icon/accessibility" -> GlyphShape.PERSON
			else -> null
		}

	private fun steps(slider: AbstractSliderButton): Int {
		if (!optionValues.declaringClass.isInstance(slider)) return 0
		val values = optionValues.get(slider)
		if (!smallest.declaringClass.isInstance(values)) return 0
		return largest.invoke(values) as Int - smallest.invoke(values) as Int
	}

	private fun Component.hasOwnStyle(): Boolean =
		toFlatList().any {
			val style = it.style
			style.color != null || style.isBold || style.isItalic || style.isUnderlined || style.isStrikethrough ||
				style.isObfuscated || style.font != FontDescription.DEFAULT
		}
}

internal fun field(owner: String, name: String): Field =
	Class.forName(hookSymbols[owner].replace('/', '.'))
		.getDeclaredField(hookSymbols.field(owner, name))
		.apply { isAccessible = true }

internal fun method(owner: String, name: String, desc: String, vararg parameters: Class<*>): Method =
	Class.forName(hookSymbols[owner].replace('/', '.'))
		.getDeclaredMethod(hookSymbols.method(owner, name, desc), *parameters)
		.apply { isAccessible = true }
