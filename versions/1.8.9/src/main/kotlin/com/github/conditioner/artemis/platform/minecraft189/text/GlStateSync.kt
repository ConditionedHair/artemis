package com.github.conditioner.artemis.platform.minecraft189.text

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import java.lang.reflect.Field
import net.minecraft.client.renderer.GlStateManager
import org.apache.logging.log4j.LogManager

internal object GlStateSync {
	private const val STATE_MANAGER = "net/minecraft/client/renderer/GlStateManager"
	private const val TEXTURE_STATE = "net/minecraft/client/renderer/GlStateManager\$TextureState"
	private const val BLEND_STATE = "net/minecraft/client/renderer/GlStateManager\$BlendState"
	private val BLEND_FACTORS = listOf("srcFactor", "dstFactor", "srcFactorAlpha", "dstFactorAlpha")

	private val logger = LogManager.getLogger("Artemis GL State Sync")

	private class TextureFields(
		val units: Field,
		val activeUnit: Field,
		val textureName: Field,
	)

	private val textureFields: TextureFields? by lazy {
		runCatching {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val manager = GlStateManager::class.java
			val state = Class.forName(mappings[TEXTURE_STATE].replace('/', '.'), false, manager.classLoader)
			TextureFields(
				manager.getDeclaredField(mappings.field(STATE_MANAGER, "textureState")).apply { isAccessible = true },
				manager.getDeclaredField(mappings.field(STATE_MANAGER, "activeTextureUnit")).apply { isAccessible = true },
				state.getDeclaredField(mappings.field(TEXTURE_STATE, "textureName")).apply { isAccessible = true },
			)
		}.onFailure { logger.error("Artemis could not resolve GlStateManager texture state", it) }
			.getOrNull()
	}

	private class BlendFields(
		val state: Field,
		val factors: List<Field>,
	)

	private val blendFields: BlendFields? by lazy {
		runCatching {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val manager = GlStateManager::class.java
			val state = Class.forName(mappings[BLEND_STATE].replace('/', '.'), false, manager.classLoader)
			BlendFields(
				manager.getDeclaredField(mappings.field(STATE_MANAGER, "blendState")).apply { isAccessible = true },
				BLEND_FACTORS.map { state.getDeclaredField(mappings.field(BLEND_STATE, it)).apply { isAccessible = true } },
			)
		}.onFailure { logger.error("Artemis could not resolve GlStateManager blend state", it) }
			.getOrNull()
	}

	fun blendFactors(): IntArray {
		val fields = blendFields ?: return intArrayOf(770, 771, 1, 0)
		val state = fields.state.get(null)
		return IntArray(fields.factors.size) { fields.factors[it].getInt(state) }
	}

	fun forgetTexture() {
		val fields = textureFields
		if (fields == null) {
			GlStateManager.bindTexture(0)
			return
		}
		val units = fields.units.get(null) as Array<*>
		val unit = fields.activeUnit.getInt(null)
		fields.textureName.setInt(units[unit], -1)
	}

	fun forgetColour() = GlStateManager.resetColor()
}
