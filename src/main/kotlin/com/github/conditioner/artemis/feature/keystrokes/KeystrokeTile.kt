package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.UiElement
import com.github.conditioner.artemis.ui.element.text.ChromaTextElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

open class KeystrokeTile(
    private var inputMapping: InputCodes.InputMapping?,
    open val x: Double,
    open val y: Double,
    open val width: Double,
    open val height: Double,
    vararg elements: UiElement,
) {
    private val elements = elements.toMutableList()
    private var keybind: KeyBindingAccess.Keybind? = null
    private var fadePercent = 0.0
    private var previousCheckTime = 0L

    constructor(
        keybind: KeyBindingAccess.Keybind,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
    ) : this(KeyBindingAccess.getInputMapping(keybind, keybind.type), x, y, width, height) {
        this.keybind = keybind
    }

    constructor(
        inputMapping: InputCodes.InputMapping?,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
    ) : this(inputMapping, x, y, width, height, keyLabel(inputMapping, width, height))

    constructor(
        keybind: KeyBindingAccess.Keybind,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        vararg elements: UiElement,
    ) : this(
        KeyBindingAccess.getInputMapping(keybind, keybind.type),
        x,
        y,
        width,
        height,
        *elements,
    ) {
        this.keybind = keybind
    }

    open fun buildContent(hud: KeystrokesHud, group: ElementGroup) {
        updateKeybind()
        val settings = hud.settings
        updateFade(settings)
        val pressed = inputMapping!!.isDown
        val background = backgroundColor(hud, settings, pressed)
        previousCheckTime = System.currentTimeMillis()
        val keyGroup = ElementGroup("keyGroup", x, y, 1.0, 1.0, Color.WHITE)
        keyGroup.addChild(RectangleElement("bg", 0.0, 0.0, width, height, background))
        addKeyLabels(keyGroup, settings, pressed)
        group.addChild(keyGroup)
    }

    private fun updateKeybind() {
        val key = keybind ?: return
        val currentMapping = KeyBindingAccess.getInputMapping(key, key.type)
        val first = elements[0]
        if (first is TextElement && first.text == inputMapping!!.displayName.split("_")[1]) {
            elements[0] = keyLabel(currentMapping, width, height)
        }
        inputMapping = currentMapping
    }

    private fun updateFade(settings: ModSettings) {
        val fadeMillis =
            if (settings.getInt("fadebetween") == 1) settings.getDouble("fadetimemillis")
            else 1.0E-5
        val elapsedFraction = (System.currentTimeMillis() - previousCheckTime) / fadeMillis
        val nextFadePercent =
            if (inputMapping!!.isDown) fadePercent + elapsedFraction
            else fadePercent - elapsedFraction
        fadePercent = Maths.clamp(nextFadePercent, 0.0, 1.0)
    }

    private fun backgroundColor(
        hud: KeystrokesHud,
        settings: ModSettings,
        pressed: Boolean,
    ): Color {
        val position = settings.get("position", ScreenPosition::class.java)
        val chroma =
            HudElements.chroma(
                x + position.getAbsoluteX(hud),
                y + position.getAbsoluteY(hud),
                if (pressed) settings.getInt("backgroundpressalpha")
                else settings.getInt("backgroundalpha"),
                4000,
            )
        val unpressedColor =
            if (settings.getBoolean("backgroundchroma")) chroma
            else
                HudElements.withAlpha(
                    settings.get("backgroundcolor", Color::class.java),
                    settings.getInt("backgroundalpha"),
                )
        val pressedColor =
            if (settings.getBoolean("backgroundpresschroma")) chroma
            else
                HudElements.withAlpha(
                    settings.get("backgroundpresscolor", Color::class.java),
                    settings.getInt("backgroundpressalpha"),
                )
        return Color(
            ((pressedColor.red - unpressedColor.red) * fadePercent + unpressedColor.red).toInt(),
            ((pressedColor.green - unpressedColor.green) * fadePercent + unpressedColor.green)
                .toInt(),
            ((pressedColor.blue - unpressedColor.blue) * fadePercent + unpressedColor.blue).toInt(),
            ((pressedColor.alpha - unpressedColor.alpha) * fadePercent + unpressedColor.alpha)
                .toInt(),
        )
    }

    private fun addKeyLabels(keyGroup: ElementGroup, settings: ModSettings, pressed: Boolean) {
        val unpressedChroma = settings.getBoolean("keychroma")
        val pressedChroma = settings.getBoolean("keypresschroma")
        val keyColor =
            if (pressed)
                HudElements.withAlpha(
                    settings.get("keypresscolor", Color::class.java),
                    settings.getInt("keypressalpha"),
                )
            else
                HudElements.withAlpha(
                    settings.get("keycolor", Color::class.java),
                    settings.getInt("keyalpha"),
                )
        for (element in elements) {
            val drawable =
                if (
                    ((unpressedChroma && !pressed) || (pressedChroma && pressed)) &&
                        element is TextElement
                )
                    ChromaTextElement.fromTextElement(element, 4000)
                else element as DrawableElement
            val tint = if (unpressedChroma) Color(255, 255, 255, keyColor.alpha) else keyColor
            keyGroup.addChild(ElementGroup("group", 0.0, 0.0, 1.0, 1.0, tint, drawable))
        }
    }

    companion object {
        private fun keyLabel(
            mapping: InputCodes.InputMapping?,
            width: Double,
            height: Double,
        ): TextElement {
            val label = mapping!!.displayName.split("_")[1]
            return TextElement(
                "key",
                label,
                width / 2.0 - ArtemisClient.platform.font.getStringWidth(label) / 2.0,
                height / 2.0 - ArtemisClient.platform.font.fontHeight / 2.0,
                1.0,
                1.0,
                Color.WHITE,
            )
        }
    }
}
