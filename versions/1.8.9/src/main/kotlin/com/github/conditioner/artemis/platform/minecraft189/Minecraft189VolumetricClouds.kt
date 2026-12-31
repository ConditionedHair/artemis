package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudDepth
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudField
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudScene
import com.github.conditioner.artemis.mod.impl.volumetricclouds.VolumetricCloudsMod
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.entity.EntityLivingBase
import net.minecraft.potion.Potion
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

internal object Minecraft189VolumetricClouds {
	private const val FAR_MARGIN = 1.1f

	private val field = CloudField(CloudVertexBuffers)
	private val matrixValues = BufferUtils.createFloatBuffer(16)
	private var failed = false

	private val pass: CloudPass? by lazy {
		runCatching { CloudPass() }
			.onFailure {
				failed = true
				println("[Artemis] Volumetric Clouds is off: ${it.message}")
			}
			.getOrNull()
	}

	fun replacesVanilla(partialTicks: Float): Boolean {
		if (VolumetricCloudsMod.active == null) {
			field.clear()
			return false
		}
		val minecraft = Minecraft.getMinecraft()
		val world = minecraft.theWorld ?: return false
		return !failed &&
			OpenGlHelper.framebufferSupported &&
			OpenGlHelper.shadersSupported &&
			world.provider.isSurfaceWorld &&
			minecraft.gameSettings.shouldRenderClouds() != 0 &&
			!minecraft.gameSettings.anaglyph &&
			OptiFineClouds.areReplaceable &&
			!isViewObscured(minecraft, partialTicks) &&
			pass != null
	}

	fun renderBeforeParticles(partialTicks: Float) = render(partialTicks, cloudsAbove = true)

	fun renderAfterWater(partialTicks: Float) = render(partialTicks, cloudsAbove = false)

	private fun render(partialTicks: Float, cloudsAbove: Boolean) {
		val mod = VolumetricCloudsMod.active ?: return
		if (!replacesVanilla(partialTicks)) return
		val minecraft = Minecraft.getMinecraft()
		val viewer = minecraft.renderViewEntity ?: return
		val world = minecraft.theWorld
		val height = world.provider.cloudHeight.toDouble()
		val y = interpolate(viewer.lastTickPosY, viewer.posY, partialTicks)
		if (mod.floatsAbove(y + viewer.eyeHeight, height) != cloudsAbove) return
		val depth = CloudDepth.extend(read(GL11.GL_PROJECTION_MATRIX), mod.farthest * FAR_MARGIN)
		val color = world.getCloudColour(partialTicks)
		val scene =
			CloudScene(
				cameraX = interpolate(viewer.lastTickPosX, viewer.posX, partialTicks),
				cameraY = y,
				cameraZ = interpolate(viewer.lastTickPosZ, viewer.posZ, partialTicks),
				matrix = multiply(depth.projection, read(GL11.GL_MODELVIEW_MATRIX)),
				farthest = mod.farthest,
				height = height,
				ticks = world.totalWorldTime + partialTicks.toDouble(),
				sunAngle = world.getCelestialAngleRadians(partialTicks),
				red = color.xCoord.toFloat(),
				green = color.yCoord.toFloat(),
				blue = color.zCoord.toFloat(),
				depthScale = depth.scale,
				depthOffset = depth.offset,
			)
		pass?.draw(mod.compose(field, scene))
	}

	private fun isViewObscured(minecraft: Minecraft, partialTicks: Float): Boolean {
		val viewer = minecraft.renderViewEntity ?: return true
		if (viewer is EntityLivingBase && viewer.isPotionActive(Potion.blindness)) return true
		return ActiveRenderInfo.getBlockAtEntityViewpoint(minecraft.theWorld, viewer, partialTicks).material.isLiquid
	}

	private fun interpolate(previous: Double, current: Double, partialTicks: Float) =
		previous + (current - previous) * partialTicks

	private fun read(name: Int): FloatArray {
		matrixValues.clear()
		GL11.glGetFloat(name, matrixValues)
		return FloatArray(16).also { matrixValues.get(it) }
	}

	private fun multiply(left: FloatArray, right: FloatArray): FloatArray =
		FloatArray(16) { index ->
			val row = index % 4
			val column = index - row
			(0..3).sumOf { left[it * 4 + row].toDouble() * right[column + it] }.toFloat()
		}
}
