package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.client.ArtemisClient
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
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WorldsScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.GuiSelectWorld
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

internal class ArtemisScreen(
	private val content: RetainedScreen? = null,
	private val original: GuiScreen? = null,
) : GuiScreen(), ClientScreenBridge {
	private var heldButton: Int? = null
	private var opened = false

	override val hidesHud = content != null

	init {
		content?.hosted = true
	}

	private fun input(action: Screen.() -> Unit) {
		when {
			content == null -> ScreenController.inputScreen?.action()
			mc.currentScreen === this -> ReplacedScreens.attempt { content.action() }
		}
	}

	override fun initGui() {
		if (content == null || opened) return
		opened = true
		Keyboard.enableRepeatEvents(true)
		ReplacedScreens.attempt(content::opened)
	}

	override fun onGuiClosed() {
		if (content == null) return
		opened = false
		heldButton = null
		Keyboard.enableRepeatEvents(false)
		content.cancelInteraction()
		ReplacedScreens.attempt(content::exit)
	}

	override fun updateScreen() {
		if (original != null && !ReplacedScreens.allowed) mc.displayGuiScreen(original)
	}

	override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
		if (content == null) return
		drawDefaultBackground()
		ReplacedScreens.attempt {
			Minecraft189RenderState.shared {
				ArtemisClient.platform.renderer.beginScreenLayer()
				content.renderScreen()
			}
		}
	}

	override fun keyTyped(character: Char, keyCode: Int) {
	}

	override fun handleKeyboardInput() {
		if (content == null) return super.handleKeyboardInput()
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
