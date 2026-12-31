package com.github.conditioner.artemis.mod.impl.volumetricclouds

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion

class VolumetricCloudsMod : ConfigurableMod(), ModDescriptor by Companion {
	init {
		settings.group("Shape")
	}

	private val coverage = settings.int("coverage", DEFAULT_COVERAGE, "Coverage", COVERAGE)
	private val thickness = settings.int("thickness", DEFAULT_THICKNESS, "Thickness", THICKNESS)
	private val height = settings.int("height", 0, "Height Offset", HEIGHT)
	private val speed = settings.double("speed", 1.0, "Speed", SPEED)

	init {
		settings.group("Look")
	}

	private val opacity = settings.int("opacity", DEFAULT_OPACITY, "Opacity", OPACITY)
	private val shading = settings.int("shading", DEFAULT_SHADING, "Shading", SHADING)
	private val glow = settings.boolean("glow", true, "Sun Glow")

	init {
		settings.group("Performance")
	}

	private val detail = settings.choice("detail", CloudDetail.MEDIUM, "Detail")
	private val distance = settings.int("distance", DEFAULT_DISTANCE, "Distance", DISTANCE)

	init {
		instance = this
	}

	val farthest: Float
		get() = distance.value.coerceIn(DISTANCE).toFloat()

	private val shape: CloudShape
		get() =
			CloudShape(
				coverage.value.coerceIn(COVERAGE) / 100f,
				thickness.value.coerceIn(THICKNESS).toFloat(),
				detail.value.spacing,
			)

	fun floatsAbove(cameraY: Double, vanillaHeight: Double): Boolean = cameraY < base(vanillaHeight) + shape.lowest

	fun <B : Any> compose(field: CloudField<B>, scene: CloudScene): CloudFrame<B> {
		val shape = shape
		val reach = minOf(farthest, scene.farthest)
		val drift = field.advance(scene.ticks, speed.value.coerceIn(SPEED))
		val draws =
			field.draws(
				scene.cameraX + drift,
				scene.cameraY - base(scene.height),
				scene.cameraZ,
				reach.toDouble(),
				shape,
				CloudFrustum(scene.matrix),
			)
		return CloudFrame(uniforms(scene, shape, reach), opacity.value.coerceIn(OPACITY) / 100f, draws)
	}

	private fun base(vanillaHeight: Double) = vanillaHeight + height.value.coerceIn(HEIGHT)

	private fun uniforms(scene: CloudScene, shape: CloudShape, reach: Float): FloatArray {
		val light = CloudLight(scene, shading.value.coerceIn(SHADING) / 100f, glow.value)
		return scene.matrix +
			floatArrayOf(light.directionX, light.directionY, 0f, light.glowStrength) +
			light.top + PUFF_OPACITY +
			light.underside + shape.thickness +
			floatArrayOf(reach * FADE_START, reach, swell(scene, ACROSS_PER_TICK), swell(scene, ALONG_PER_TICK)) +
			floatArrayOf(CloudShape.PUFF_HALF_WIDTH, CloudShape.PUFF_HALF_HEIGHT, CloudShape.SWELL, scene.depthScale) +
			light.glowColor + scene.depthOffset
	}

	private fun swell(scene: CloudScene, perTick: Double): Float = (scene.ticks * perTick % (2.0 * Math.PI)).toFloat()

	companion object : ModDescriptor {
		override val id = "VolumetricClouds"
		override val displayName = "Volumetric Clouds"
		override val description = "Replaces the flat clouds with soft, see-through ones that have depth."
		override val category = ModCategory.VISUAL
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		const val UNIFORM_FLOATS = 40
		const val PLACEMENT_FLOATS = 8

		private val COVERAGE = 10..90
		private val THICKNESS = 8..96
		private val HEIGHT = -64..128
		private val SPEED = 0.0..5.0
		private val OPACITY = 20..100
		private val SHADING = 0..100
		private val DISTANCE = 256..1536
		private const val DEFAULT_COVERAGE = 42
		private const val DEFAULT_THICKNESS = 40
		private const val DEFAULT_OPACITY = 95
		private const val DEFAULT_SHADING = 20
		private const val DEFAULT_DISTANCE = 768
		private const val PUFF_OPACITY = 0.27f
		private const val FADE_START = 0.55f
		private const val ACROSS_PER_TICK = 0.01
		private const val ALONG_PER_TICK = 0.007

		private var instance: VolumetricCloudsMod? = null

		val active: VolumetricCloudsMod?
			get() = instance?.takeIf { it.enabled.value }
	}
}
