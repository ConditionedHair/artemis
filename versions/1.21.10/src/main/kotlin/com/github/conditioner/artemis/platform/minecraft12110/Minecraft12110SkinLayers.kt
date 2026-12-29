package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinCache
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinLayersMod
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMask
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMesh
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMeshes
import com.mojang.blaze3d.ProjectionType
import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.model.SkullModel
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.SubmitNodeStorage
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.player.PlayerSkin

internal object Minecraft12110SkinLayers {
	private const val DEFAULT_SKINS = "textures/entity/player/"

	private val masks = ConcurrentHashMap<ResourceLocation, SkinMask>()
	private val skins = SkinCache(create = ::SkinMeshes)
	private val headSkins = WeakHashMap<RenderType, ResourceLocation>()
	private val handPose = PoseStack()
	private var drawing = false
	private var skin: SkinMeshes? = null

	fun textureLoaded(texture: ResourceLocation, image: NativeImage) {
		if (texture.path.startsWith(DEFAULT_SKINS)) skinLoaded(texture, image)
	}

	fun skinLoaded(texture: ResourceLocation, image: NativeImage) {
		val mask = SkinMask.of(image.width, image.height) { x, y -> image.getPixel(x, y) ushr 24 }
		if (mask == null) masks.remove(texture) else masks[texture] = mask
	}

	fun headSkin(renderType: RenderType, skin: PlayerSkin) {
		headSkins[renderType] = skin.body().texturePath()
	}

	fun begin(submit: SubmitNodeStorage.ModelSubmit<*>, renderType: RenderType) {
		val state = submit.state()
		if (state is AvatarRenderState) {
			drawing = true
			skin =
				if (SkinLayersMod.playerShown(isSelf(state), distanceSquared(submit))) meshes(state.skin.body().texturePath()) else null
		} else if (submit.model() is SkullModel) {
			val texture = headSkins[renderType] ?: return
			drawing = true
			skin = if (SkinLayersMod.headShown(distanceSquared(submit))) meshes(texture) else null
		}
	}

	fun end() {
		drawing = false
		skin = null
	}

	fun bindHand(texture: ResourceLocation, arm: ModelPart) {
		val meshes = if (SkinLayersMod.playerShown(true, 0.0)) meshes(texture) else null
		arm.visit(handPose) { _, _, _, cube -> if (cube is SkinLayerCube) cube.handSkin = meshes }
	}

	fun mesh(cube: SkinLayerCube): SkinMesh? =
		(if (drawing) skin else cube.handSkin)?.takeIf { SkinLayersMod.partShown(cube.box) }?.get(cube.box)

	private fun meshes(texture: ResourceLocation): SkinMeshes? = masks[texture]?.let { skins[texture, it] }

	private fun isSelf(state: AvatarRenderState): Boolean = state.id == Minecraft.getInstance().player?.id

	private fun distanceSquared(submit: SubmitNodeStorage.ModelSubmit<*>): Double {
		if (RenderSystem.getProjectionType() != ProjectionType.PERSPECTIVE) return 0.0
		val pose = submit.pose().pose()
		return (pose.m30() * pose.m30() + pose.m31() * pose.m31() + pose.m32() * pose.m32()).toDouble()
	}
}
