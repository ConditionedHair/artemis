package com.github.conditioner.artemis.ui.render

import java.awt.Color

abstract class FontRenderer {
    abstract val fontHeight: Int

    abstract fun getStringWidth(text: String): Int

    abstract fun drawString(
        text: String,
        x: Double,
        y: Double,
        scaleX: Double,
        scaleY: Double,
        color: Color,
    )
}
