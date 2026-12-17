package com.github.conditioner.artemis.mod.impl.itemphysics

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.render.ModelTransform

/** Makes dropped items lie flat and rotate in flight when enabled. */
open class ItemPhysicsMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		instance = this
	}

	/** Returns false without drawing when the caller should retain its vanilla transform. */
	fun render(transform: ModelTransform, input: ItemPhysicsInput): Boolean {
		if (!enabled.value) return false
		transform.translate(input.x, input.y + 0.01F * input.groundScaleY, input.z)
		transform.rotate(90F, 1F, 0F, 0F)
		if (!input.onGround) {
			transform.rotate(input.bobOffset * 5000F, input.motionY.toFloat(), input.motionX.toFloat(), 0F)
		}
		return true
	}

	companion object : ModDescriptor {
		override val displayName: String = "Item Physics"
		override val description get() = "Dropped items lie flat and tumble."
		override val category get() = ModCategory.VISUAL
		override val id: String = "ItemPhysics"
		override val supportedVersions: Array<String>
			get() = arrayOf("1.8.9")

		@get:JvmStatic
		var instance: ItemPhysicsMod? = null
			private set
	}
}
