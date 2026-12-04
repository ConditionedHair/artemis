package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.RenderGuiEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.input.mouse.MouseClickEvent
import com.github.conditioner.artemis.event.input.mouse.MouseDragEvent
import com.github.conditioner.artemis.event.input.mouse.MouseReleaseEvent
import com.github.conditioner.artemis.game.GameAccess
import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.util.Collections

/**
 * Game-thread-owned screen lifecycle, input routing and renderer access. Use show/close rather than
 * mutating the active-screen snapshot. Interactive screens capture game input through the selected
 * platform; HUD overlays do not.
 */
object ScreenController {
    private val screens = ArrayList<Screen>()
    private var inputScreenOpen = false
    private var inputScreenNeedsUpdate = false
    private var installedRenderer: GuiRenderer? = null

    fun registerEvents() {
        EventManager.register(this, this::render)
        EventManager.register(this, this::mouseClicked)
        EventManager.register(this, this::mouseDragged)
        EventManager.register(this, this::mouseReleased)
        EventManager.register(this, this::keyPressed)
    }

    /** Installs a platform renderer, or a recording renderer in tests, before building screens. */
    @get:JvmStatic
    @set:JvmStatic
    var renderer: GuiRenderer
        get() =
            installedRenderer ?: throw NullPointerException("GUI renderer has not been installed")
        set(value) {
            installedRenderer = value
        }

    /** Returns an immutable snapshot in rendering order. */
    @get:JvmStatic
    val activeScreens: List<Screen>
        get() = Collections.unmodifiableList(ArrayList(screens))

    /** Only the frontmost input-capturing screen receives game input. */
    @get:JvmStatic
    val inputScreen: Screen?
        get() = screens.lastOrNull { it.capturesGameInput }

    /** Opens a screen and invokes its initialisation callback. */
    @JvmStatic
    fun show(screen: Screen) {
        if (screen.capturesGameInput) (inputScreen as? RetainedScreen)?.cancelInteraction()
        screens.add(screen)
        screen.init()
        inputScreenNeedsUpdate = true
    }

    /** Closes an active screen. Closing an absent screen has no effect. */
    @JvmStatic
    fun close(screen: Screen?) {
        if (screen != null && screens.remove(screen)) {
            (screen as? RetainedScreen)?.cancelInteraction()
            screen.exit()
            inputScreenNeedsUpdate = true
        }
    }

    @JvmStatic fun isScreenOpen(type: Class<out Screen>): Boolean = screens.any(type::isInstance)

    private fun synchronizeInputScreen() {
        var inputRequired = false
        for (screen in screens) {
            inputRequired = inputRequired or screen.capturesGameInput
        }
        if (inputRequired && !inputScreenOpen) {
            ArtemisClient.platform.openClientScreen()
            inputScreenOpen = true
        } else if (!inputRequired && inputScreenOpen) {
            GameAccess.displayScreen(null)
            inputScreenOpen = false
        }
        inputScreenNeedsUpdate = false
    }

    @JvmStatic
    fun render(event: RenderGuiEvent) {
        if (inputScreenNeedsUpdate) synchronizeInputScreen()
        for (screen in activeScreens) {
            screen.preRender()
            screen.renderScreen()
        }
    }

    @JvmStatic
    fun mouseClicked(event: MouseClickEvent) {
        inputScreen?.mouseClicked(event.button, InputState.mouseX, InputState.mouseY)
    }

    @JvmStatic
    fun mouseDragged(event: MouseDragEvent) {
        inputScreen?.mouseDragged(event.button, InputState.mouseX, InputState.mouseY)
    }

    @JvmStatic
    fun mouseReleased(event: MouseReleaseEvent) {
        inputScreen?.mouseReleased(event.button, InputState.mouseX, InputState.mouseY)
    }

    @JvmStatic
    fun keyPressed(event: KeyPressEvent) {
        inputScreen?.keyTyped(event.key, event.character, event.isRepeatEvent)
    }
}
