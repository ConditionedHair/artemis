package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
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
import java.lang.reflect.Field
import java.lang.reflect.Method
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiButtonRealmsProxy
import net.minecraft.client.gui.GuiControls
import net.minecraft.client.gui.GuiListButton
import net.minecraft.client.gui.GuiLockIconButton
import net.minecraft.client.gui.GuiOptionButton
import net.minecraft.client.gui.GuiOptionSlider
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiScreenDemo
import net.minecraft.client.gui.GuiSlider
import net.minecraft.client.gui.GuiTextField
import net.minecraft.client.gui.achievement.GuiAchievements
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraft.client.resources.I18n
import net.minecraft.client.settings.GameSettings
import net.minecraft.client.settings.GameSettings.Options
import net.minecraft.client.settings.KeyBinding
import net.minecraft.entity.player.EnumPlayerModelParts
import org.lwjgl.input.Mouse

internal object Minecraft189Controls {
	const val MODULES_BUTTON = 18_973

	private const val MIPMAP_STEPS = 4
	private const val WELL_MARGIN = 1.0
	private const val KEY_LIST_TOP = 63
	private const val KEY_LIST_FOOTER = 32
	private const val GUI = "net/minecraft/client/gui"

	private val buttonHeight by lazy { field("$GUI/GuiButton", "height") }
	private val listButtonOn by lazy { field("$GUI/GuiListButton", "field_175216_o") }
	private val listButtonName by lazy { field("$GUI/GuiListButton", "localizationStr") }
	private val skinPart by lazy { field("$GUI/GuiCustomizeSkin\$ButtonPart", "playerModelParts") }
	private val optionSliderValue by lazy { field("$GUI/GuiOptionSlider", "sliderValue") }
	private val optionSliderOption by lazy { field("$GUI/GuiOptionSlider", "options") }
	private val worldSliderValue by lazy { field("$GUI/GuiSlider", "sliderPosition") }
	private val worldSliderName by lazy { field("$GUI/GuiSlider", "name") }
	private val soundSliderValue by lazy { field("$GUI/GuiScreenOptionsSounds\$Button", "field_146156_o") }
	private val soundSliderName by lazy { field("$GUI/GuiScreenOptionsSounds\$Button", "field_146152_s") }
	private val soundSliderDragging by lazy { field("$GUI/GuiScreenOptionsSounds\$Button", "field_146155_p") }
	private val pageForward by lazy { field("$GUI/GuiScreenBook\$NextPageButton", "field_146151_o") }
	private val textFieldWidth by lazy { field("$GUI/GuiTextField", "width") }
	private val textFieldHeight by lazy { field("$GUI/GuiTextField", "height") }
	private val textFieldEnabled by lazy { field("$GUI/GuiTextField", "isEnabled") }

	private var drawingKey: KeyBinding? = null
	private var conflictTooltip: String? = null

	@JvmStatic
	fun styled(): Boolean =
		ControlStyle.active && !hasGreyPanel(Minecraft.getMinecraft().currentScreen)

	private fun hasGreyPanel(screen: GuiScreen?): Boolean =
		screen is GuiContainer || screen is GuiAchievements || screen is GuiScreenDemo

	@JvmStatic
	fun drawButton(button: Any): Boolean =
		button !is GuiButtonRealmsProxy && ControlStyle.attempt {
			val widget = button as GuiButton
			val key = drawingKey
			draw(widget, box(widget, widget.isMouseOver), if (key == null) describe(widget) else keycap(widget, key))
		}

	@JvmStatic
	fun drawIcon(button: Any, mouseX: Int, mouseY: Int): Boolean {
		if (!styled()) return false
		val widget = button as GuiButton
		if (!widget.visible) return true
		return ControlStyle.attempt {
			val control =
				if (widget is GuiLockIconButton) {
					val locked = widget.func_175230_c()
					Control.Icon(if (locked) GlyphShape.LOCK else GlyphShape.UNLOCK, locked)
				} else {
					Control.Icon(GlyphShape.GLOBE)
				}
			draw(widget, box(widget, isUnder(widget, mouseX, mouseY)), control)
		}
	}

	@JvmStatic
	fun drawPage(button: Any, mouseX: Int, mouseY: Int): Boolean {
		val widget = button as GuiButton
		if (!styled() || !widget.visible) return false
		return ControlStyle.attempt {
			val shape = if (pageForward.getBoolean(widget)) GlyphShape.CHEVRON else GlyphShape.BACK
			draw(widget, box(widget, isUnder(widget, mouseX, mouseY)), Control.Icon(shape))
		}
	}

	private fun isUnder(widget: GuiButton, mouseX: Int, mouseY: Int): Boolean {
		val left = widget.xPosition
		val top = widget.yPosition
		return mouseX in left until left + widget.buttonWidth && mouseY in top until top + buttonHeight.getInt(widget)
	}

	@JvmStatic
	fun drawKeycap(button: Any, minecraft: Any, mouseX: Int, mouseY: Int, key: Any) {
		drawingKey = key as KeyBinding
		try {
			(button as GuiButton).drawButton(minecraft as Minecraft, mouseX, mouseY)
		} finally {
			drawingKey = null
		}
	}

	@JvmStatic
	fun drawPendingTooltip(mouseX: Int, mouseY: Int) {
		val text = conflictTooltip ?: return
		conflictTooltip = null
		if (!styled()) return
		val platform = ArtemisClient.platform
		if (mouseY < KEY_LIST_TOP || mouseY >= platform.scaledHeight - KEY_LIST_FOOTER) return
		ControlStyle.attempt {
			ControlPainter.tooltip(
				platform.renderer, listOf(text), mouseX.toDouble(), mouseY.toDouble(), platform.scaledWidth, platform.scaledHeight,
			)
		}
	}

	@JvmStatic
	fun drawFieldWell(field: Any): Boolean {
		if (!styled()) return false
		return ControlStyle.attempt {
			val widget = field as GuiTextField
			val box =
				ControlBox(
					x = widget.xPosition - WELL_MARGIN,
					y = widget.yPosition - WELL_MARGIN,
					width = textFieldWidth.getInt(widget) + WELL_MARGIN * 2,
					height = textFieldHeight.getInt(widget) + WELL_MARGIN * 2,
					hovered = false,
					focused = widget.isFocused,
					pressed = false,
					enabled = textFieldEnabled.getBoolean(widget),
				)
			draw(widget, box, Control.Field)
		}
	}

	private fun draw(widget: Any, box: ControlBox, control: Control) =
		Minecraft189RenderState.shared { ControlPainter.draw(ArtemisClient.platform.renderer, widget, box, control) }

	private fun box(button: GuiButton, hovered: Boolean) =
		ControlBox(
			x = button.xPosition.toDouble(),
			y = button.yPosition.toDouble(),
			width = button.buttonWidth.toDouble(),
			height = buttonHeight.getInt(button).toDouble(),
			hovered = hovered,
			focused = false,
			pressed = hovered && Mouse.isButtonDown(0),
			enabled = button.enabled,
		)

	private fun describe(button: GuiButton): Control =
		when {
			button is GuiOptionButton -> option(button)
			button is GuiListButton ->
				Control.Switch(I18n.format(listButtonName.get(button) as String), listButtonOn.getBoolean(button))
			button is GuiOptionSlider -> {
				val option = optionSliderOption.get(button) as Options
				slider(
					button, I18n.format(option.enumString), optionSliderValue.getFloat(button), button.dragging,
					if (option == Options.MIPMAP_LEVELS) MIPMAP_STEPS else 0,
				)
			}
			button is GuiSlider ->
				slider(
					button, I18n.format(worldSliderName.get(button) as String), worldSliderValue.getFloat(button),
					button.isMouseDown,
				)
			soundSliderValue.declaringClass.isInstance(button) ->
				slider(
					button, soundSliderName.get(button) as String, soundSliderValue.getFloat(button),
					soundSliderDragging.getBoolean(button),
				)
			skinPart.declaringClass.isInstance(button) -> {
				val part = skinPart.get(button) as EnumPlayerModelParts
				Control.Switch(part.func_179326_d().formattedText, part in Minecraft.getMinecraft().gameSettings.modelParts)
			}
			Minecraft189Deletion.isDelete(button) -> HoldToConfirm.control(button, button.displayString, button.isMouseOver)
			else -> push(button)
		}

	private fun option(button: GuiOptionButton): Control {
		val option = button.returnEnumOptions() ?: return push(button)
		val settings = Minecraft.getMinecraft().gameSettings
		val name = I18n.format(option.enumString)
		if (option.enumBoolean) return Control.Switch(name, settings.getOptionOrdinalValue(option))
		val (index, count) = choice(settings, option) ?: return push(button)
		return Control.Cycle(name, ControlText.split(button.displayString, name).second, index, count)
	}

	private fun choice(settings: GameSettings, option: Options): Pair<Int, Int>? =
		when (option) {
			Options.RENDER_CLOUDS -> settings.clouds to 3
			Options.AMBIENT_OCCLUSION -> settings.ambientOcclusion to 3
			Options.PARTICLES -> settings.particleSetting to 3
			Options.CHAT_VISIBILITY -> settings.chatVisibility.ordinal to 3
			Options.GUI_SCALE -> settings.guiScale to 4
			Options.GRAPHICS -> (if (settings.fancyGraphics) 1 else 0) to 2
			else -> null
		}

	private fun slider(button: GuiButton, name: String, ratio: Float, dragging: Boolean, steps: Int = 0): Control {
		val (label, value) = ControlText.split(button.displayString, name)
		return Control.Slider(label, value, ratio.toDouble(), steps, dragging)
	}

	private fun push(button: GuiButton): Control =
		Control.Push(
			button.displayString,
			ControlRole.matching { I18n.format(it) == button.displayString },
			branded = button.id == MODULES_BUTTON && button.displayString == ModulesButton.LABEL,
		)

	private fun keycap(button: GuiButton, key: KeyBinding): Control {
		val minecraft = Minecraft.getMinecraft()
		val code = key.keyCode
		val rival = minecraft.gameSettings.keyBindings.firstOrNull { it !== key && it.keyCode == code }
		val state =
			KeycapState.of(
				listening = (minecraft.currentScreen as? GuiControls)?.buttonId === key,
				unbound = code == 0,
				conflict = rival != null,
			)
		if (state == KeycapState.CONFLICT && rival != null && button.isMouseOver) {
			conflictTooltip = "Also ${I18n.format(rival.keyDescription)}"
		}
		return Control.Keycap(GameSettings.getKeyDisplayString(code), state)
	}
}

private val mappings by lazy { RuntimeMappings.configured(ArtemisClient.mappings) }

internal fun field(owner: String, name: String): Field =
	Class.forName(mappings[owner].replace('/', '.'))
		.getDeclaredField(mappings.field(owner, name))
		.apply { isAccessible = true }

internal fun method(owner: String, name: String, desc: String, vararg parameters: Class<*>): Method =
	Class.forName(mappings[owner].replace('/', '.'))
		.getDeclaredMethod(mappings.method(owner, name, desc), *parameters)
		.apply { isAccessible = true }
