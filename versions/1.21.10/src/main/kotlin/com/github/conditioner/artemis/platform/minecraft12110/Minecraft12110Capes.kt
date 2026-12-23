package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.capes.CapesMod
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.ClientAsset
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.PlayerModelPart
import net.minecraft.world.entity.player.PlayerSkin

internal object Minecraft12110Capes {
	private val defaultElytra = asset(ResourceLocation.withDefaultNamespace("textures/entity/equipment/wings/elytra.png"))

	fun apply(vanilla: PlayerSkin, player: AbstractClientPlayer): PlayerSkin {
		val cape = CapesMod.cape(player.scoreboardName) ?: return vanilla
		val elytra = if (CapesMod.showsElytra(cape)) null else vanillaElytra(vanilla, player)
		return PlayerSkin(vanilla.body(), asset(cape.texture as ResourceLocation), elytra, vanilla.model(), vanilla.secure())
	}

	fun renderType(texture: ResourceLocation): RenderType =
		if (texture.namespace == "artemis") RenderType.entityCutoutNoCull(texture) else RenderType.entitySolid(texture)

	private fun vanillaElytra(skin: PlayerSkin, player: AbstractClientPlayer): ClientAsset.Texture =
		skin.elytra() ?: skin.cape()?.takeIf { player.isModelPartShown(PlayerModelPart.CAPE) } ?: defaultElytra

	private fun asset(texture: ResourceLocation) = ClientAsset.ResourceTexture(texture, texture)
}
