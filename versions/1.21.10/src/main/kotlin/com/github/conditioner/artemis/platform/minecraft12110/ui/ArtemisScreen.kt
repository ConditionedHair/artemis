package com.github.conditioner.artemis.platform.minecraft12110.ui

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.input.InputCodes.LwjglVersion.LWJGL3
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Input
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform
import com.github.conditioner.artemis.platform.minecraft12110.field
import com.github.conditioner.artemis.ui.screen.ClientScreenBridge
import com.github.conditioner.artemis.ui.screen.ReplacedScreens
import com.github.conditioner.artemis.ui.screen.RetainedScreen
import com.github.conditioner.artemis.ui.screen.Screen as ClientScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.screen.WorldsScreen
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

internal class ArtemisScreen(
	private val content: RetainedScreen? = null,
	private val original: Screen? = null,
) : Screen(Component.literal("Artemis")), ClientScreenBridge {
	private var wheel = 0.0

	override val hidesHud = content != null

	init {
		content?.hosted = true
	}

	private fun input(action: ClientScreen.() -> Unit): Boolean {
		when {
			content == null -> ScreenController.inputScreen?.action()
			Minecraft.getInstance().screen === this -> ReplacedScreens.attempt { content.action() }
		}
		return true
	}

	fun pollMouseWheel(): Int {
		val amount = (wheel * 120.0).roundToInt()
		wheel -= amount / 120.0
		return amount
	}

	override fun isPauseScreen(): Boolean = original?.isPauseScreen == true

	override fun shouldCloseOnEsc(): Boolean = false

	override fun added() {
		if (content != null) ReplacedScreens.attempt(content::opened)
	}

	override fun tick() {
		if (original != null && !ReplacedScreens.allowed) Minecraft.getInstance().setScreen(original)
	}

	override fun render(graphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
		if (content == null) return super.render(graphics, mouseX, mouseY, partialTick)
		ReplacedScreens.attempt {
			val platform = ArtemisClient.platform as Minecraft12110Platform
			platform.render(graphics) {
				platform.renderer.beginScreenLayer()
				content.renderScreen()
			}
		}
	}

	override fun keyPressed(event: KeyEvent): Boolean =
		input { keyTyped(KeyMapping.fromCode(event.key(), LWJGL3), '\u0000', Minecraft12110Input.isRepeating) }

	override fun keyReleased(event: KeyEvent): Boolean = input { keyReleased(KeyMapping.fromCode(event.key(), LWJGL3)) }

	override fun charTyped(event: CharacterEvent): Boolean {
		val codepoint = event.codepoint()
		if (Character.isBmpCodePoint(codepoint) && event.isAllowedChatCharacter) {
			input { keyTyped(null, codepoint.toChar(), false) }
		}
		return true
	}

	override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean =
		input { mouseClicked(event.button(), event.x(), event.y()) }

	override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean =
		input { mouseDragged(event.button(), event.x(), event.y()) }

	override fun mouseReleased(event: MouseButtonEvent): Boolean =
		input { mouseReleased(event.button(), event.x(), event.y()) }

	override fun mouseScrolled(x: Double, y: Double, horizontal: Double, vertical: Double): Boolean {
		wheel += vertical
		return true
	}

	override fun removed() {
		if (content == null) {
			ScreenController.activeScreens.asReversed().filter { it.capturesGameInput }.forEach(ScreenController::close)
			return
		}
		wheel = 0.0
		content.cancelInteraction()
		ReplacedScreens.attempt(content::exit)
	}

	companion object {
		private val parent by lazy { field("net/minecraft/client/gui/screens/worldselection/SelectWorldScreen", "lastScreen") }

		fun replacing(screen: Any?): Any? {
			if (screen?.javaClass != SelectWorldScreen::class.java || !ReplacedScreens.allowed) return screen
			val back = { Minecraft.getInstance().setScreen(parent.get(screen) as Screen?) }
			return ArtemisScreen(WorldsScreen(back), screen as Screen)
		}
	}
}
