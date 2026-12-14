package com.github.conditioner.artemis.platform.minecraft189.nametag

import com.github.conditioner.artemis.mod.impl.nametag.NametagVisibility
import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.Render
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.entity.Entity
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.item.EntityArmorStand
import net.minecraft.entity.player.EntityPlayer

/** Called only on the game/render thread; no game types are resolved by transformers. */
object NativeNametagHooks {
	private var inventoryDepth = 0

	private fun category(entity: Entity) = when (entity) {
		is EntityPlayer -> NametagVisibility.Category.PLAYER
		is EntityArmorStand -> NametagVisibility.Category.ARMOR_STAND
		else -> NametagVisibility.Category.OTHER
	}

	private fun visible(entity: Entity) = NametagVisibility.visible(
		NametagsMod.currentStyle(), category(entity), Minecraft.getMinecraft().gameSettings.hideGUI,
	)

	/** Replaces only the F1 operand of vanilla's final conjunction, not the conjunction. */
	@JvmStatic
	fun guiEnabled(vanilla: Boolean, entity: Entity): Boolean =
		if (NametagsMod.currentStyle() == null) vanilla else visible(entity)

	/** Replaces only the camera-identity comparison. Invisibility/riders still run. */
	@JvmStatic
	fun isCameraEntity(entity: Entity, camera: Entity?): Boolean {
		if (entity !== camera) return false
		val client = Minecraft.getMinecraft()
		return entity !== client.thePlayer || !NametagVisibility.selfVisible(
			NametagsMod.currentStyle(), client.gameSettings.thirdPersonView != 0, inventoryDepth > 0,
		)
	}

	/** Run after canRenderName succeeds. Sneaking never gains a through-wall pass. */
	@JvmStatic
	fun renderSneaking(renderer: Render<*>, entity: EntityLivingBase, x: Double, y: Double, z: Double): Boolean {
		val style = NametagsMod.currentStyle() ?: return false
		if (!visible(entity)) return true
		NativeNametagRenderer.draw(
			renderer, entity, entity.displayName.formattedText,
			x, y - if (entity.isChild) entity.height / 2.0 else 0.0, z, style, true,
		)
		return true
	}

	/** All normal labels, including vanilla scoreboard lines, arrive with their original text. */
	@JvmStatic
	fun renderLabel(renderer: Render<*>, entity: Entity, text: String, x: Double, y: Double, z: Double): Boolean {
		val style = NametagsMod.currentStyle() ?: return false
		if (!visible(entity)) return true
		NativeNametagRenderer.draw(renderer, entity, text, x, y, z, style, false)
		return true
	}

	/** Bracket the actual native inventory preview call, including exceptional exits. */
	@JvmStatic
	fun renderInventoryEntity(manager: RenderManager, entity: Entity, x: Double, y: Double, z: Double, yaw: Float, partialTicks: Float): Boolean {
		inventoryDepth++
		try {
			return manager.renderEntityWithPosYaw(entity, x, y, z, yaw, partialTicks)
		} finally {
			inventoryDepth--
		}
	}
}
