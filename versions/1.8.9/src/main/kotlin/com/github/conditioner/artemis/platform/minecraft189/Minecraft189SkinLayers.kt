package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinBox
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinCache
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinLayersMod
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMask
import java.awt.image.BufferedImage
import java.util.Collections
import java.util.WeakHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelPlayer
import net.minecraft.client.model.ModelRenderer
import net.minecraft.client.renderer.entity.RenderPlayer
import net.minecraft.client.renderer.texture.ITextureObject
import net.minecraft.util.ResourceLocation

internal object Minecraft189SkinLayers {
	private val masks: MutableMap<ITextureObject, SkinMask> = Collections.synchronizedMap(WeakHashMap())
	private val skins = SkinCache(create = ::SkinLayerLists, release = SkinLayerLists::release)
	private val heads = mutableListOf<SkinLayerRenderer>()
	private var headDistanceSquared = 0.0

	fun skinLoaded(texture: ITextureObject, image: BufferedImage?) {
		val mask = image?.let { SkinMask.of(it.width, it.height) { x, y -> it.getRGB(x, y) ushr 24 } }
		if (mask == null) masks.remove(texture) else masks[texture] = mask
	}

	fun install(renderer: RenderPlayer) {
		val model = renderer.mainModel
		val slim = model.bipedLeftArmwear.cubeList.single().run { posX2 - posX1 } == SLIM_ARM_WIDTH
		with(model) {
			bipedHeadwear = SkinLayerRenderer(this, bipedHeadwear, SkinBox.HAT)
			bipedBodyWear = SkinLayerRenderer(this, bipedBodyWear, SkinBox.JACKET)
			bipedLeftArmwear =
				SkinLayerRenderer(this, bipedLeftArmwear, if (slim) SkinBox.SLIM_LEFT_SLEEVE else SkinBox.LEFT_SLEEVE)
			bipedRightArmwear =
				SkinLayerRenderer(this, bipedRightArmwear, if (slim) SkinBox.SLIM_RIGHT_SLEEVE else SkinBox.RIGHT_SLEEVE)
			bipedLeftLegwear = SkinLayerRenderer(this, bipedLeftLegwear, SkinBox.LEFT_TROUSERS)
			bipedRightLegwear = SkinLayerRenderer(this, bipedRightLegwear, SkinBox.RIGHT_TROUSERS)
		}
	}

	fun installHead(vanilla: ModelRenderer, model: ModelBase): ModelRenderer =
		SkinLayerRenderer(model, vanilla, SkinBox.HEAD).also(heads::add)

	fun bindPlayer(renderer: RenderPlayer, player: AbstractClientPlayer) {
		val minecraft = Minecraft.getMinecraft()
		val distanceSquared = minecraft.renderViewEntity?.getDistanceSqToEntity(player) ?: 0.0
		val lists = if (SkinLayersMod.playerShown(player === minecraft.thePlayer, distanceSquared)) lists(player.locationSkin) else null
		with(renderer.mainModel) {
			bind(bipedHeadwear, lists)
			bind(bipedBodyWear, lists)
			bind(bipedLeftArmwear, lists)
			bind(bipedRightArmwear, lists)
			bind(bipedLeftLegwear, lists)
			bind(bipedRightLegwear, lists)
		}
	}

	fun beginHead(x: Float, y: Float, z: Float) {
		headDistanceSquared = (x * x + y * y + z * z).toDouble()
		heads.forEach { it.lists = null }
	}

	fun bindHead(skin: ResourceLocation) {
		if (!SkinLayersMod.headShown(headDistanceSquared)) return
		val lists = lists(skin)
		heads.forEach { bind(it, lists) }
	}

	private fun bind(renderer: ModelRenderer, lists: SkinLayerLists?) {
		(renderer as? SkinLayerRenderer)?.let { layer -> layer.lists = lists?.takeIf { SkinLayersMod.partShown(layer.box) } }
	}

	private fun lists(skin: ResourceLocation): SkinLayerLists? =
		Minecraft.getMinecraft().textureManager.getTexture(skin)?.let(masks::get)?.let { skins[skin, it] }

	private const val SLIM_ARM_WIDTH = 3f
}
