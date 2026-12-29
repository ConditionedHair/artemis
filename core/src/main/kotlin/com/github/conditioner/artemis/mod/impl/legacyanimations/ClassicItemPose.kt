package com.github.conditioner.artemis.mod.impl.legacyanimations

import com.github.conditioner.artemis.ui.render.ModelTransform

object ClassicItemPose {
	private const val TOOL_SCALE = 0.625F
	private const val SMALL_ITEM_SCALE = 0.375F

	fun firstPerson(transform: ModelTransform, item: HeldItem) {
		if (!item.sprite) return
		if (item.rod) transform.rotate(180F, 0F, 1F, 0F)
		sprite(transform)
	}

	fun thirdPerson(transform: ModelTransform, item: HeldItem, blocking: Boolean) {
		when {
			item.use == HeldItemUse.BOW -> {
				transform.translate(0.0, 0.125, 0.3125)
				transform.rotate(-20F, 0F, 1F, 0F)
				tool(transform)
			}
			item.tool -> {
				if (item.rod) {
					transform.rotate(180F, 0F, 0F, 1F)
					transform.translate(0.0, -0.125, 0.0)
				}
				if (blocking) {
					transform.translate(0.05, 0.0, -0.1)
					transform.rotate(-50F, 0F, 1F, 0F)
					transform.rotate(-10F, 1F, 0F, 0F)
					transform.rotate(-60F, 0F, 0F, 1F)
				}
				transform.translate(0.0, 0.1875, 0.0)
				tool(transform)
			}
			else -> {
				transform.translate(0.25, 0.1875, -0.1875)
				transform.scale(SMALL_ITEM_SCALE, SMALL_ITEM_SCALE, SMALL_ITEM_SCALE)
				transform.rotate(60F, 0F, 0F, 1F)
				transform.rotate(-90F, 1F, 0F, 0F)
				transform.rotate(20F, 0F, 0F, 1F)
			}
		}
		sprite(transform)
	}

	fun stretchBow(transform: ModelTransform, stretch: Float) {
		transform.rotate(-335F, 0F, 0F, 1F)
		transform.rotate(-50F, 0F, 1F, 0F)
		transform.translate(0.0, 0.5, 0.0)
		transform.scale(1F, 1F, stretch)
		transform.translate(0.0, -0.5, 0.0)
		transform.rotate(50F, 0F, 1F, 0F)
		transform.rotate(335F, 0F, 0F, 1F)
	}

	private fun tool(transform: ModelTransform) {
		transform.scale(TOOL_SCALE, -TOOL_SCALE, TOOL_SCALE)
		transform.rotate(-100F, 1F, 0F, 0F)
		transform.rotate(45F, 0F, 1F, 0F)
	}

	private fun sprite(transform: ModelTransform) {
		transform.translate(0.0, -0.3, 0.0)
		transform.scale(1.5F, 1.5F, 1.5F)
		transform.rotate(50F, 0F, 1F, 0F)
		transform.rotate(335F, 0F, 0F, 1F)
		transform.translate(-0.4375, 0.4375, -0.03125)
		transform.rotate(180F, 0F, 1F, 0F)
	}
}
