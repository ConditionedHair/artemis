package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinBox
import net.minecraft.client.model.ModelBase
import net.minecraft.client.model.ModelRenderer
import net.minecraft.client.renderer.GlStateManager

internal class SkinLayerRenderer(model: ModelBase, vanilla: ModelRenderer, val box: SkinBox) : ModelRenderer(model, box.u, box.v) {
	var lists: SkinLayerLists? = null

	init {
		cubeList = vanilla.cubeList
		setRotationPoint(vanilla.rotationPointX, vanilla.rotationPointY, vanilla.rotationPointZ)
		model.boxList.remove(this)
		model.boxList[model.boxList.indexOf(vanilla)] = this
	}

	override fun render(scale: Float) {
		val list = lists?.get(box) ?: return super.render(scale)
		if (isHidden || !showModel || list == SkinLayerLists.EMPTY) return
		GlStateManager.pushMatrix()
		GlStateManager.translate(offsetX, offsetY, offsetZ)
		postRender(scale)
		GlStateManager.callList(list)
		GlStateManager.popMatrix()
	}
}
