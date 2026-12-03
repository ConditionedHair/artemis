package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.ui.render.FontRenderer
import java.awt.Color
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager

class Minecraft189FontRenderer : FontRenderer() {
    override val fontHeight: Int
        get() = Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT

    override fun getStringWidth(text: String): Int =
        Minecraft.getMinecraft().fontRendererObj.getStringWidth(text)

    override fun drawString(
        text: String,
        x: Double,
        y: Double,
        scaleX: Double,
        scaleY: Double,
        color: Color,
    ) {
        Minecraft189RenderState().use {
            GlStateManager.enableBlend()
            GlStateManager.translate(x, y + scaleY, 0.0)
            GlStateManager.scale(scaleX, scaleY, 1.0)
            Minecraft.getMinecraft().fontRendererObj.drawString(text, 0f, 0f, color.rgb, false)
        }
    }
}
