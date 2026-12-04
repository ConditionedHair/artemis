package com.github.conditioner.artemis.feature.movement

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyPressEvent
import com.github.conditioner.artemis.event.input.keyboard.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.minecraft189.input.Minecraft189MovementInput
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import net.minecraft.client.Minecraft
import net.minecraft.client.settings.KeyBinding

/** Short key taps toggle movement; holds of at least 500 ms leave toggle state unchanged. */
open class ToggleMovementMod :
    ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    private var sprintPressTime = 0L
    var isSprintToggled = false
        private set

    private var sneakPressTime = 0L
    var isSneakToggled = false
        private set

    init {
        EventManager.register(this, this::onTick)
        EventManager.register(this, this::onKeyPress)
        EventManager.register(this, this::onKeyRelease)
        instance = this
    }

    open fun onTick(event: TickEvent) {
        if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return
        val client = Minecraft.getMinecraft()
        if (
            client.thePlayer != null && client.thePlayer.movementInput !is Minecraft189MovementInput
        ) {
            client.thePlayer.movementInput = Minecraft189MovementInput(client.gameSettings)
        }
    }

    open fun onKeyPress(event: KeyPressEvent) {
        if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return
        val settings = Minecraft.getMinecraft().gameSettings
        if (event.key!!.equals(getInputMapping(settings.keyBindSprint)))
            sprintPressTime = System.currentTimeMillis()
        if (event.key.equals(getInputMapping(settings.keyBindSneak)))
            sneakPressTime = System.currentTimeMillis()
    }

    open fun onKeyRelease(event: KeyReleaseEvent) {
        if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return
        val settings = Minecraft.getMinecraft().gameSettings
        if (
            event.key!!.equals(getInputMapping(settings.keyBindSprint)) &&
                System.currentTimeMillis() - sprintPressTime < TAP_THRESHOLD_MILLIS
        )
            isSprintToggled = !isSprintToggled
        if (
            event.key.equals(getInputMapping(settings.keyBindSneak)) &&
                System.currentTimeMillis() - sneakPressTime < TAP_THRESHOLD_MILLIS
        )
            isSneakToggled = !isSneakToggled
    }

    override val displayName: String = "ToggleSprint"

    override val id: String = "ToggleSprintSneak"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        private const val TAP_THRESHOLD_MILLIS = 500L

        @get:JvmStatic
        var instance: ToggleMovementMod? = null
            private set

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf("togglesprint" to 0, "togglesneak" to 0)

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Toggle Sprint", "togglesprint"),
                    BooleanSettingControl("Toggle Sneak", "togglesneak"),
                )
            )

        private fun getInputMapping(binding: KeyBinding): InputCodes.InputMapping? =
            InputCodes.getInputMapping(
                binding.keyCode,
                InputCodes.LwjglVersion.LWJGL2,
                InputCodes.KeyMapping::class.java,
            )
    }
}
