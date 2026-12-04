package com.github.conditioner.artemis.feature.keystrokes

import net.minecraft.client.Minecraft
import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/** Minecraft binding codes: positive keyboard keys, mouse button minus 100, or unbound zero. */
object KeyBindingAccess {
    enum class Keybind {
        FORWARD,
        LEFT,
        BACK,
        RIGHT,
        JUMP,
        ATTACK,
        USE,
        SPRINT,
        SNEAK,
    }

    private var tickCodes = IntArray(Keybind.entries.size)
    private var tickHeld = BooleanArray(Keybind.entries.size)

    fun code(key: Keybind): Int {
        val settings = Minecraft.getMinecraft()?.gameSettings ?: return 0
        return when (key) {
            Keybind.FORWARD -> settings.keyBindForward
            Keybind.LEFT -> settings.keyBindLeft
            Keybind.BACK -> settings.keyBindBack
            Keybind.RIGHT -> settings.keyBindRight
            Keybind.JUMP -> settings.keyBindJump
            Keybind.ATTACK -> settings.keyBindAttack
            Keybind.USE -> settings.keyBindUseItem
            Keybind.SPRINT -> settings.keyBindSprint
            Keybind.SNEAK -> settings.keyBindSneak
        }.keyCode
    }

    fun label(key: Keybind): String {
        return when (val code = code(key)) {
            0 -> "NONE"
            -100 -> "LMB"
            -99 -> "RMB"
            -98 -> "MMB"
            in -97..-1 -> "MOUSE ${code + 101}"
            in 1 until Keyboard.KEYBOARD_SIZE -> Keyboard.getKeyName(code) ?: "KEY $code"
            else -> "NONE"
        }
    }

    /** Raw hardware state, intentionally unaffected by Minecraft screens or binding suppression. */
    fun held(key: Keybind, perTick: Boolean): Boolean {
        val code = code(key)
        if (code == 0) return false
        return if (perTick) tickCodes[key.ordinal] == code && tickHeld[key.ordinal] else poll(code)
    }

    internal fun snapshot() {
        val codes = IntArray(Keybind.entries.size) { code(Keybind.entries[it]) }
        val held = BooleanArray(codes.size) { poll(codes[it]) }
        tickCodes = codes
        tickHeld = held
    }

    internal fun reset() {
        tickCodes.fill(0)
        tickHeld.fill(false)
    }

    private fun poll(code: Int): Boolean =
        when (code) {
            in 1 until Keyboard.KEYBOARD_SIZE -> Keyboard.isCreated() && Keyboard.isKeyDown(code)

            in -100..-1 ->
                Mouse.isCreated() &&
                    code + 100 < Mouse.getButtonCount() &&
                    Mouse.isButtonDown(code + 100)

            else -> false
        }
}
