package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingEngine
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingSnapshot
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingWorld
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientChunkCache
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Leashable
import net.minecraft.world.entity.boss.enderdragon.EndCrystal
import net.minecraft.world.entity.monster.Guardian
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.phys.AABB

/**
 * 1.21.10 side of [CullingEngine]. A snapshot is open from `LevelRenderer.extractVisibleEntities`
 * HEAD to `extractVisibleBlockEntities` RETURN. Candidates are recorded while vanilla visits them,
 * so entity boxes are each renderer's own `getBoundingBoxForCulling` (protected, overridden by
 * living, minecart, sniffer and happy ghast renderers) and only objects vanilla would draw are
 * traced. Render thread only, except [Blocks], which the culling thread reads.
 */
internal object Minecraft12110EntityCulling {
	/** The snapshot being filled this frame, or null when no pass is wanted. */
	private var open: CullingSnapshot? = null

	/** This frame draws everything: culling is off, or the player is a spectator who sees through blocks. */
	private var bypass = true

	private var blockEntities = false
	private var labels = false
	private var cameraEntity: Entity? = null

	/** `LevelRenderer.extractVisibleEntities` HEAD. */
	fun beginFrame(camera: Camera) {
		open = null
		cameraEntity = null
		val mod = OptimizationsMod.instance?.takeIf { it.entityCullingActive }
		val client = Minecraft.getInstance()
		val level = client.level
		bypass = mod == null || level == null || client.player?.isSpectator != false
		if (mod == null || level == null || bypass) {
			CullingEngine.clear()
			return
		}
		if (!CullingEngine.wantsSnapshot()) return
		val position = camera.position
		cameraEntity = camera.entity
		blockEntities = mod.blockEntityCullingActive
		labels = mod.nametagsThroughWalls.value && NametagsMod.currentStyle()?.hideAll != true
		open = CullingSnapshot(
			Blocks(level.chunkSource, level.minY, level.maxY),
			position.x,
			position.y,
			position.z,
			mod.cullingDistanceBlocks,
			level.entityCount.coerceAtLeast(64),
		)
	}

	/** `LevelRenderer.extractVisibleBlockEntities` RETURN: hands the frame's candidates to the worker. */
	fun endFrame() {
		val snapshot = open ?: return
		open = null
		cameraEntity = null
		CullingEngine.submit(snapshot)
	}

	/** `EntityRenderer.shouldRender`, with vanilla's culling box before its frustum inflation. */
	fun entityCandidate(entity: Entity, box: AABB) {
		val snapshot = open ?: return
		if (alwaysDrawn(entity)) return
		snapshot.add(entity, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ)
	}

	/** `EntityRenderDispatcher.shouldRender`, before every return. */
	fun entityVisible(vanilla: Boolean, entity: Entity): Boolean =
		vanilla && (bypass || OptimizationsMod.instance?.entityCullingActive != true || !CullingEngine.isCulled(entity))

	/**
	 * `BlockEntityRenderDispatcher.tryExtractRenderState` HEAD; true skips extraction, so nothing is
	 * submitted. Records the candidate first while a snapshot is open.
	 */
	fun blockEntityCulled(blockEntity: BlockEntity): Boolean {
		if (bypass || OptimizationsMod.instance?.blockEntityCullingActive != true) return false
		open?.takeIf { blockEntities }?.let { snapshot ->
			val renderer = Minecraft.getInstance().blockEntityRenderDispatcher
				.getRenderer<BlockEntity, BlockEntityRenderState>(blockEntity)
			// Beacons, end gateways and structure blocks draw far beyond their block.
			if (renderer != null && !renderer.shouldRenderOffScreen()) {
				val pos = blockEntity.blockPos
				// One block of margin covers double chests, banners, beds and moving pistons.
				snapshot.add(
					blockEntity,
					pos.x - 1.0,
					pos.y - 1.0,
					pos.z - 1.0,
					pos.x + 2.0,
					pos.y + 2.0,
					pos.z + 2.0,
				)
			}
		}
		return CullingEngine.isCulled(blockEntity)
	}

	/**
	 * The camera, what it rides or carries, glowing outlines, beams and leashes that reach beyond the
	 * box, and labels that show through walls.
	 */
	private fun alwaysDrawn(entity: Entity): Boolean {
		val camera = cameraEntity
		return camera != null && (entity === camera || entity.hasIndirectPassenger(camera) || camera.hasIndirectPassenger(entity)) ||
			Minecraft.getInstance().shouldEntityAppearGlowing(entity) ||
			entity is Guardian && entity.hasActiveAttackTarget() ||
			entity is EndCrystal && entity.beamTarget != null ||
			entity is Leashable && entity.leashHolder != null ||
			labels && (entity is Player || entity.shouldShowName())
	}

	/** Read on the culling thread. Racy by design: a torn read only shows something it could have hidden. */
	private class Blocks(
		private val chunks: ClientChunkCache,
		private val minY: Int,
		private val maxY: Int,
	) : CullingWorld {
		private val pos = BlockPos.MutableBlockPos()
		private var chunk: LevelChunk? = null
		private var chunkX = 0
		private var chunkZ = 0

		override fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean {
			if (chunk != null && this.chunkX == chunkX && this.chunkZ == chunkZ) return true
			chunk = null
			val loaded = chunks.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false) ?: return false
			chunk = loaded
			this.chunkX = chunkX
			this.chunkZ = chunkZ
			return true
		}

		override fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean {
			if (y !in minY..maxY) return false
			// isSolidRender: canOcclude and a full-block occlusion shape, as 1.8.9's isOpaqueCube && isFullCube.
			return chunk?.getBlockState(pos.set(x, y, z))?.isSolidRender ?: false
		}
	}
}
