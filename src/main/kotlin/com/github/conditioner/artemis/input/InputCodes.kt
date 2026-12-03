package com.github.conditioner.artemis.input

import org.lwjgl.input.Keyboard
import org.lwjgl.input.Mouse

/** Translates LWJGL key/button codes; unknown codes return null. Polling uses LWJGL 2. */
object InputCodes {
    interface InputMapping {
        val isDown: Boolean

        val displayName: String
    }

    enum class KeyMapping(private val lwjgl2: Int, private val lwjgl3: Int) : InputMapping {
        KEY_ESCAPE(1, 256),
        KEY_F1(59, 290),
        KEY_F2(60, 291),
        KEY_F3(61, 292),
        KEY_F4(62, 293),
        KEY_F5(63, 294),
        KEY_F6(64, 295),
        KEY_F7(65, 296),
        KEY_F8(66, 297),
        KEY_F9(67, 298),
        KEY_F10(68, 299),
        KEY_F11(87, 300),
        KEY_F12(88, 301),
        KEY_TILDA(41, 96),
        KEY_ONE(2, 49),
        KEY_TWO(3, 50),
        KEY_THREE(4, 51),
        KEY_FOUR(5, 52),
        KEY_FIVE(6, 53),
        KEY_SIX(7, 54),
        KEY_SEVEN(8, 55),
        KEY_EIGHT(9, 56),
        KEY_NINE(10, 57),
        KEY_ZERO(11, 48),
        KEY_MINUS(12, 45),
        KEY_EQUALS(13, 61),
        KEY_BACKSPACE(14, 259),
        KEY_TAB(15, 258),
        KEY_Q(16, 81),
        KEY_W(17, 87),
        KEY_E(18, 69),
        KEY_R(19, 82),
        KEY_T(20, 84),
        KEY_Y(21, 89),
        KEY_U(22, 85),
        KEY_I(23, 73),
        KEY_O(24, 79),
        KEY_P(25, 80),
        KEY_LEFTBRACKET(26, 91),
        KEY_RIGHTBRACKET(27, 93),
        KEY_BACKSLASH(43, 92),
        KEY_CAPSLOCK(58, 280),
        KEY_A(30, 65),
        KEY_S(31, 83),
        KEY_D(32, 68),
        KEY_F(33, 70),
        KEY_G(34, 71),
        KEY_H(35, 72),
        KEY_J(36, 74),
        KEY_K(37, 75),
        KEY_L(38, 76),
        KEY_SEMICOLON(39, 59),
        KEY_QUOTATION(40, 39),
        KEY_ENTER(28, 257),
        KEY_LSHIFT(42, 340),
        KEY_Z(44, 90),
        KEY_X(45, 88),
        KEY_C(46, 67),
        KEY_V(47, 86),
        KEY_B(48, 66),
        KEY_N(49, 78),
        KEY_M(50, 77),
        KEY_COMMA(51, 44),
        KEY_PERIOD(52, 46),
        KEY_FORWARDSLASH(53, 47),
        KEY_RSHIFT(54, 344),
        KEY_LCONTROL(29, 341),
        KEY_LMETA(219, 0),
        KEY_LALT(56, 342),
        KEY_SPACE(57, 32),
        KEY_RALT(184, 346),
        KEY_RMETA(220, 0),
        KEY_MENU(184, 348),
        KEY_RCONTROL(157, 0);

        override val displayName: String
            get() = name

        override val isDown: Boolean
            get() = Keyboard.isCreated() && Keyboard.isKeyDown(lwjgl2)

        companion object {
            @JvmStatic
            fun getKeyMapping(code: Int, version: LwjglVersion): KeyMapping? = entries.firstOrNull {
                codeForVersion(version, it.lwjgl2, it.lwjgl3) == code
            }
        }
    }

    enum class LwjglVersion {
        LWJGL2,
        LWJGL3,
    }

    enum class MouseMapping(private val lwjgl2: Int, private val lwjgl3: Int) : InputMapping {
        BUTTON_ZERO(0, 0),
        BUTTON_ONE(1, 1),
        BUTTON_TWO(2, 2);

        override val displayName: String
            get() = name

        override val isDown: Boolean
            get() = Mouse.isCreated() && Mouse.isButtonDown(lwjgl2)

        companion object {
            @JvmStatic
            fun getMouseMapping(code: Int, version: LwjglVersion): MouseMapping? =
                entries.firstOrNull {
                    codeForVersion(version, it.lwjgl2, it.lwjgl3) == code
                }
        }
    }

    @JvmStatic
    fun <T : InputMapping> getInputMapping(
        code: Int,
        version: LwjglVersion,
        type: Class<T>,
    ): T? =
        when (type) {
            KeyMapping::class.java -> type.cast(KeyMapping.getKeyMapping(code, version))
            MouseMapping::class.java -> type.cast(MouseMapping.getMouseMapping(code, version))
            else -> null
        }

    private fun codeForVersion(version: LwjglVersion, lwjgl2Code: Int, lwjgl3Code: Int): Int =
        when (version) {
            LwjglVersion.LWJGL2 -> lwjgl2Code
            LwjglVersion.LWJGL3 -> lwjgl3Code
        }
}
