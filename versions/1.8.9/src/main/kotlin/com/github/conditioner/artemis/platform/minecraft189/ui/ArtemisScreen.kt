package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL2
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RenderState
import com.github.conditioner.artemis.platform.minecraft189.field
import com.github.conditioner.artemis.platform.minecraft189.guiMouseX
import com.github.conditioner.artemis.platform.minecraft189.guiMouseY
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ReplacedScreens
import com.github.conditioner.artemis.ui.screen.RetainedScreen
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.ui.screen.ScreenHost
import com.github.conditioner.artemis.ui.screen.WorldsScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

internal class ArtemisScreen(
	content: RetainedScreen? = null,
	private val original: GuiScreen? = null,
) : GuiScreen(), ClientScreenBridge {
	private var heldButton: Int? = null
	private val host = ScreenHost(content)

	override val hidesHud = host.hasContent

	private fun input(action: Screen.() -> Unit) = host.input(mc.currentScreen === this, action)

	override fun initGui() {
		if (host.hasContent) Keyboard.enableRepeatEvents(true)
		host.opened()
	}

	override fun onGuiClosed() {
		if (!host.hasContent) return
		heldButton = null
		Keyboard.enableRepeatEvents(false)
		host.closed()
	}

	override fun updateScreen() {
		if (original != null && !ReplacedScreens.allowed) mc.displayGuiScreen(original)
	}

	override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
		if (!host.hasContent) return
		drawDefaultBackground()
		host.render(Minecraft189RenderState::shared)
	}

	override fun keyTyped(character: Char, keyCode: Int) {
	}

	override fun handleKeyboardInput() {
		if (!host.hasContent) return super.handleKeyboardInput()
		val key = KeyMapping.fromCode(Keyboard.getEventKey(), LWJGL2)
		input {
			if (Keyboard.getEventKeyState()) keyTyped(key, Keyboard.getEventCharacter(), Keyboard.isRepeatEvent())
			else keyReleased(key)
		}
		mc.dispatchKeypresses()
	}

	override fun handleMouseInput() {
		val x = guiMouseX(Mouse.getEventX())
		val y = guiMouseY(Mouse.getEventY())
		val button = Mouse.getEventButton()
		when {
			button >= 0 && Mouse.getEventButtonState() -> {
				heldButton = button
				input { mouseClicked(button, x, y) }
			}
			button >= 0 -> {
				heldButton = null
				input { mouseReleased(button, x, y) }
			}
			Mouse.getEventDX() != 0 || Mouse.getEventDY() != 0 ->
				heldButton?.let { input { mouseDragged(it, x, y) } }
		}
	}

	companion object {
		private val parent by lazy { field("net/minecraft/client/gui/GuiSelectWorld", "parentScreen") }

		fun replacing(screen: Any?): Any? {
			if (screen?.javaClass != GuiSelectWorld::class.java || !ReplacedScreens.allowed) return screen
			val back = { Minecraft.getMinecraft().displayGuiScreen(parent.get(screen) as GuiScreen?) }
			return ArtemisScreen(WorldsScreen(back), screen as GuiScreen)
		}
	}
}
