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

/**
 * Frustum culling for `EffectRenderer.renderParticles` and `renderLitParticles`, which in vanilla
 * draw every particle. Render thread only. Any doubt draws the particle.
 */
internal object Minecraft189ParticleCulling {
	/** Particles draw up to about 0.7 blocks from their position and move during the frame. */
	private const val MARGIN = 1.0

	private var frustum: Frustum? = null
	private var frustumFailed = false

	/** Particle-pass HEAD: the frustum is built lazily, so an empty pass reads no GL state. */
	fun beginPass() {
		frustum = null
		frustumFailed = false
	}

	/** Replaces vanilla's `renderParticle` call: draws unless the particle is surely off screen. */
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

	/**
	 * Built from the GL matrices the particles are about to be drawn with, positioned where vanilla
	 * offsets them from: `EntityFX.interpPos`, which `renderParticles` sets before its loop and
	 * `renderLitParticles` reuses.
	 */
	private fun currentFrustum(): Frustum? {
		frustum?.let { return it }
		if (frustumFailed) return null
		return runCatching {
			Frustum(ClippingHelperImpl.getInstance()).apply {
				setPosition(EntityFX.interpPosX, EntityFX.interpPosY, EntityFX.interpPosZ)
			}
		}.onFailure { frustumFailed = true }.getOrNull().also { frustum = it }
	}

	/**
	 * Pickups fly towards the collector, mob appearances draw at the camera, and explosion and
	 * firework flashes draw quads wider than the margin.
	 */
	private fun drawnAwayFromBox(particle: EntityFX): Boolean =
		particle is EntityPickupFX ||
			particle is MobAppearance ||
			particle is EntityLargeExplodeFX ||
			particle is EntityFirework.OverlayFX
}
