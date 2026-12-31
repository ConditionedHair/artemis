package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudField
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudScene
import com.github.conditioner.artemis.mod.impl.volumetricclouds.VolumetricCloudsMod
import net.minecraft.client.Minecraft
import net.minecraft.util.ARGB
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.material.FogType

internal object Minecraft12110VolumetricClouds {
	private const val FAR_MARGIN = 0.95f

	private val field = CloudField(CloudVertexBuffers)

	private val shaderPackInUse: () -> Boolean by lazy {
		runCatching {
			val api = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
			val iris = api.getMethod("getInstance").invoke(null)
			val inUse = api.getMethod("isShaderPackInUse")
			val query = { inUse.invoke(iris) as Boolean }
			query
		}
			.getOrDefault { false }
	}

	fun render(color: Int, height: Float, ticks: Float): Boolean {
		val mod = VolumetricCloudsMod.active
		if (mod == null) {
			field.clear()
			return false
		}
		val minecraft = Minecraft.getInstance()
		val level = minecraft.level ?: return false
		val camera = Minecraft12110Camera.sample() ?: return false
		if (isViewObscured(minecraft) || shaderPackInUse() || !CloudPass.isReady()) return false
		val partialTicks = minecraft.deltaTracker.getGameTimeDeltaPartialTick(false)
		val scene =
			CloudScene(
				cameraX = camera.x,
				cameraY = camera.y,
				cameraZ = camera.z,
				matrix = camera.matrix,
				farthest = minecraft.gameRenderer.depthFar * FAR_MARGIN,
				height = height.toDouble(),
				ticks = ticks.toDouble(),
				sunAngle = level.getSunAngle(partialTicks),
				red = ARGB.redFloat(color),
				green = ARGB.greenFloat(color),
				blue = ARGB.blueFloat(color),
			)
		CloudPass.draw(mod.compose(field, scene), minecraft.mainRenderTarget, minecraft.levelRenderer.cloudsTarget)
		return true
	}

	private fun isViewObscured(minecraft: Minecraft): Boolean {
		val viewer = minecraft.cameraEntity as? LivingEntity
		return minecraft.gameRenderer.mainCamera.fluidInCamera != FogType.NONE ||
			viewer != null && (viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS))
	}
}
