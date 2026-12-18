package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import net.minecraft.client.particle.EntityFX
import net.minecraft.client.particle.EntityFirework
import net.minecraft.client.particle.EntityLargeExplodeFX
import net.minecraft.client.particle.EntityPickupFX
import net.minecraft.client.particle.MobAppearance
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.culling.ClippingHelperImpl
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.entity.Entity

internal object Minecraft189ParticleCulling {
	private const val MARGIN = 1.0

	private var frustum: Frustum? = null
	private var frustumFailed = false

	fun beginPass() {
		frustum = null
		frustumFailed = false
	}

	fun render(
		particle: EntityFX,
		renderer: WorldRenderer,
		viewer: Entity,
		partialTicks: Float,
		rotationX: Float,
		rotationZ: Float,
		rotationYZ: Float,
		rotationXY: Float,
		rotationXZ: Float,
	) {
		if (!offScreen(particle)) {
			particle.renderParticle(renderer, viewer, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ)
		}
	}

	private fun offScreen(particle: EntityFX): Boolean {
		if (OptimizationsMod.instance?.particleCullingActive != true || drawnAwayFromBox(particle)) return false
		val box = particle.entityBoundingBox ?: return false
		val view = currentFrustum() ?: return false
		val minX = box.minX - MARGIN
		val minY = box.minY - MARGIN
		val minZ = box.minZ - MARGIN
		val maxX = box.maxX + MARGIN
		val maxY = box.maxY + MARGIN
		val maxZ = box.maxZ + MARGIN
		if (!(minX.isFinite() && minY.isFinite() && minZ.isFinite() && maxX.isFinite() && maxY.isFinite() && maxZ.isFinite())) {
			return false
		}
		return !view.isBoxInFrustum(minX, minY, minZ, maxX, maxY, maxZ)
	}

	private fun currentFrustum(): Frustum? {
		frustum?.let { return it }
		if (frustumFailed) return null
		return runCatching {
			Frustum(ClippingHelperImpl.getInstance()).apply {
				setPosition(EntityFX.interpPosX, EntityFX.interpPosY, EntityFX.interpPosZ)
			}
		}.onFailure { frustumFailed = true }.getOrNull().also { frustum = it }
	}

	private fun drawnAwayFromBox(particle: EntityFX): Boolean =
		particle is EntityPickupFX ||
			particle is MobAppearance ||
			particle is EntityLargeExplodeFX ||
			particle is EntityFirework.OverlayFX
}
