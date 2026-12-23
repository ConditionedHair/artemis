package com.github.conditioner.artemis.platform.minecraft189.hud

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.lang.reflect.Method
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.GuiIngame
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.init.Blocks
import net.minecraft.item.Item
import net.minecraft.potion.Potion

internal object LiveOverlayPasses {
	private const val GUI_INGAME = "net/minecraft/client/gui/GuiIngame"
	private const val RESOLUTION = "Lnet/minecraft/client/gui/ScaledResolution;"

	private class OverlayMethods(
		val vignette: Method,
		val pumpkin: Method,
		val portal: Method,
		val showCrosshair: Method,
	)

	private val methods: OverlayMethods by lazy {
		val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
		val type = GuiIngame::class.java
		val float = Float::class.javaPrimitiveType!!
		val resolution = ScaledResolution::class.java
		fun resolve(name: String, desc: String, vararg parameters: Class<*>): Method =
			type.getDeclaredMethod(mappings.method(GUI_INGAME, name, desc), *parameters).apply { isAccessible = true }
		OverlayMethods(
			resolve("renderVignette", "(F$RESOLUTION)V", float, resolution),
			resolve("renderPumpkinOverlay", "($RESOLUTION)V", resolution),
			resolve("renderPortal", "(F$RESOLUTION)V", float, resolution),
			resolve("showCrosshair", "()Z"),
		)
	}

	fun vignette(gui: GuiIngame, brightness: Float, resolution: ScaledResolution) {
		methods.vignette.invoke(gui, brightness, resolution)
	}

	fun pumpkin(gui: GuiIngame, resolution: ScaledResolution) {
		methods.pumpkin.invoke(gui, resolution)
	}

	fun portal(gui: GuiIngame, timeInPortal: Float, resolution: ScaledResolution) {
		methods.portal.invoke(gui, timeInPortal, resolution)
	}

	fun drawUnder(gui: GuiIngame, partialTicks: Float, resolution: ScaledResolution) {
		val mc = Minecraft.getMinecraft()
		val player = mc.thePlayer ?: return
		GlStateManager.enableBlend()
		if (Minecraft.isFancyGraphicsEnabled()) {
			vignette(gui, player.getBrightness(partialTicks), resolution)
		} else {
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
		}
		val helmet = player.inventory.armorItemInSlot(3)
		if (mc.gameSettings.thirdPersonView == 0 && helmet != null && helmet.item == Item.getItemFromBlock(Blocks.pumpkin)) {
			pumpkin(gui, resolution)
		}
		if (!player.isPotionActive(Potion.confusion)) {
			val portalTime = player.prevTimeInPortal + (player.timeInPortal - player.prevTimeInPortal) * partialTicks
			if (portalTime > 0f) portal(gui, portalTime, resolution)
		}
	}

	fun drawCrosshair(gui: GuiIngame, resolution: ScaledResolution) {
		GlStateManager.color(1f, 1f, 1f, 1f)
		Minecraft.getMinecraft().textureManager.bindTexture(Gui.icons)
		GlStateManager.enableBlend()
		if (methods.showCrosshair.invoke(gui) == true) {
			GlStateManager.tryBlendFuncSeparate(775, 769, 1, 0)
			GlStateManager.enableAlpha()
			gui.drawTexturedModalRect(resolution.scaledWidth / 2 - 7, resolution.scaledHeight / 2 - 7, 0, 0, 16, 16)
		}
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
	}

	fun finishOverlayState() {
		GlStateManager.color(1f, 1f, 1f, 1f)
		GlStateManager.disableLighting()
		GlStateManager.enableAlpha()
	}
}
