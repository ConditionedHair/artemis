package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.ui.render.FirstPersonItemRenderer
import java.lang.reflect.Method
import net.minecraft.client.renderer.ItemRenderer

internal class Minecraft189FirstPersonItemRenderer(private val renderer: Any) : FirstPersonItemRenderer {
	override fun transform(equipProgress: Float, swingProgress: Float) {
		TRANSFORM.invoke(renderer, equipProgress, swingProgress)
	}

	private companion object {
		val TRANSFORM: Method by lazy(LazyThreadSafetyMode.NONE) {
			val name =
				RuntimeMappings.configured(ArtemisClient.mappings)
					.method("net/minecraft/client/renderer/ItemRenderer", "transformFirstPersonItem", "(FF)V")
			val float = Float::class.javaPrimitiveType
			ItemRenderer::class.java.getDeclaredMethod(name, float, float).apply { isAccessible = true }
		}
	}
}
