package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Renderer
import com.github.conditioner.artemis.ui.chrome.MenuFontMetrics
import com.github.conditioner.artemis.ui.chrome.NativeButtonTheme
import com.github.conditioner.artemis.ui.chrome.NativeSliderTheme
import java.lang.reflect.Field
import net.minecraft.client.gui.GuiButton

/** Exact native types only: unknown subclasses retain their original painting and behaviour. */
object NativeControlHooks {
	private val renderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }
	private data class Skin(val position: Field? = null)

	private val skins = object : ClassValue<Skin?>() {
		override fun computeValue(type: Class<*>): Skin? {
			val positionNames = when (type.name) {
				"awj", "net.minecraft.client.gui.GuiOptionSlider", "net.optifine.gui.GuiOptionSliderOF" -> arrayOf("sliderValue", "p")
				"avx", "net.minecraft.client.gui.GuiSlider" -> arrayOf("sliderPosition", "p")
				"axz\$a", "net.minecraft.client.gui.GuiScreenOptionsSounds\$Button" -> arrayOf("field_146156_o", "o")
				"net.optifine.shaders.gui.GuiSliderShaderOption" -> arrayOf("sliderValue")
				"avs", "net.minecraft.client.gui.GuiButton",
				"awe", "net.minecraft.client.gui.GuiOptionButton",
				"awb", "net.minecraft.client.gui.GuiListButton",
				"axx\$a", "net.minecraft.client.gui.GuiCustomizeSkin\$ButtonPart",
				"axn\$1", "net.minecraft.client.gui.GuiOptions\$1",
				"net.optifine.gui.GuiButtonOF", "net.optifine.gui.GuiOptionButtonOF",
				"net.optifine.shaders.gui.GuiButtonShaderOption", "net.optifine.shaders.gui.GuiButtonEnumShaderOption" -> return Skin()
				else -> return null
			}
			return generateSequence(type) { it.superclass }
				.firstNotNullOfOrNull { owner ->
					owner.declaredFields
						.firstOrNull {
							it.name in positionNames && it.type == Float::class.javaPrimitiveType
						}
						?.apply { isAccessible = true }
				}
				?.let(::Skin)
		}
	}

	@JvmStatic
	fun isSupported(button: GuiButton): Boolean = skins.get(button.javaClass) != null

	@JvmStatic
	fun drawButton(button: GuiButton, width: Int, height: Int, hovered: Boolean): Boolean {
		val skin = skins.get(button.javaClass) ?: return false
		val font = if (MenuFontMetrics.supports(button.displayString)) renderer.menuRenderer else renderer
		val position = skin.position
		if (position == null) {
			NativeButtonTheme.draw(font, button.displayString, button.xPosition, button.yPosition, width, height, button.enabled, hovered)
		} else {
			// Read the final native normalised position, including option/shader snapping.
			// Vanilla maps mouse travel between x + 4 and x + width - 4.
			NativeSliderTheme.drawSlider(font, button.displayString, button.xPosition, button.yPosition, width, height, button.enabled, hovered, position.getFloat(button).toDouble(), trackInset = 4.0)
		}
		return true
	}
}
