package com.github.conditioner.artemis.platform.minecraft189.render

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.reflection.ClassAccess
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer

/** Keeps reflective vanilla item-renderer invocation in the native adapter. */
internal class Minecraft189FirstPersonItemRenderer(private val renderer: Any) : FirstPersonItemRenderer {
	override fun transform(equipProgress: Float, swingProgress: Float) {
		val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
		val rendererName = "net/minecraft/client/renderer/ItemRenderer"
		val rendererClass = mappings[rendererName].replace('/', '.')
		val transformMethod = mappings.method(rendererName, "transformFirstPersonItem", "(FF)V")
		ClassAccess.getAccess(rendererClass)!!.getMethod(
			transformMethod,
			Float::class.javaPrimitiveType!!,
			Float::class.javaPrimitiveType!!,
		)!!
			.invoke(renderer, equipProgress, swingProgress)
	}
}
