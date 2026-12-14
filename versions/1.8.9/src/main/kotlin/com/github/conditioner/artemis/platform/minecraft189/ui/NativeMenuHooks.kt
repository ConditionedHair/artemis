package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Renderer
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RenderState
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.chrome.MainMenuArt
import com.github.conditioner.artemis.ui.chrome.NativeMenuLayout
import com.github.conditioner.artemis.ui.render.ArtemisBrand
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiButtonLanguage
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation

/** Rendering-only bridge. Minecraft still owns every action, sound, release and navigation. */
object NativeMenuHooks {
	private val renderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }
	private val layoutButtonHeight = ThreadLocal<Int>()
	private var filteredMark: DynamicTexture? = null

	private fun arrange(buttons: List<GuiButton>, width: Int, height: Int): NativeMenuLayout.Layout {
		val utility = listOf(0, 5, 4).flatMap { id -> buttons.indices.filter { buttons[it].id == id } }
		// Two unscaled 12px warning lines, a backdrop and breathing room.
		return NativeMenuLayout.arrange(width, height, buttons.size, utility, warningHeight = 32.0)
	}

	/** GuiButton.setWidth owns the protected height write, only during this layout scope. */
	@JvmStatic
	fun resizeHeight(nativeHeight: Int): Int = layoutButtonHeight.get() ?: nativeHeight

	@JvmStatic
	fun layout(buttons: MutableList<GuiButton>, width: Int, height: Int) {
		// Only this main-menu layout replaces the native utility controls. Native IDs
		// still route to GuiMainMenu.actionPerformed, without affecting other screens.
		for (index in buttons.indices) {
			val button = buttons[index]
			val icon = NativeMenuUtilityIcon.forButton(button.id) ?: continue
			if (button.javaClass == GuiButton::class.java || button is GuiButtonLanguage) {
				buttons[index] = NativeMenuIconButton(button, icon)
			}
		}
		val layout = arrange(buttons, width, height)
		for (placement in layout.buttons) {
			val button = buttons[placement.index]
			button.xPosition = placement.x
			button.yPosition = placement.y
			layoutButtonHeight.set(placement.height)
			try {
				button.setWidth(placement.width)
			} finally {
				layoutButtonHeight.remove()
			}
		}
	}

	@JvmStatic
	fun drawMainMenu(buttons: List<GuiButton>, width: Int, height: Int) {
		val menu = renderer.menuRenderer
		val layout = arrange(buttons, width, height)
		// The first main-menu frame can precede the resource-upload tick. Never bind
		// the resource-pack fallback location and cache/log a missing branding texture.
		val mark = ImageResources.getResource("artemis-mark.png") as ResourceLocation
		val texture = Minecraft.getMinecraft().textureManager.getTexture(mark) as? DynamicTexture
		if (texture != null && texture !== filteredMark) {
			Minecraft189RenderState().use { texture.setBlurMipmap(true, false) }
			filteredMark = texture
		}
		MainMenuArt.draw(menu, layout, width, height, "MINECRAFT 1.8.9") { x, y, size ->
			if (texture != null) ArtemisBrand.draw(menu, x, y, size)
		}
	}

}
