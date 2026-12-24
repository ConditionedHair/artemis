package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingSnapshot
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingWorld
import com.github.conditioner.artemis.mod.impl.optimizations.culling.EntityCulling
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

internal object Minecraft12110EntityCulling {
	private var cameraEntity: Entity? = null

	fun beginFrame(camera: Camera) {
		cameraEntity = null
		val client = Minecraft.getInstance()
		val level = client.level
		EntityCulling.begin(level != null && client.player?.isSpectator == false) { distance ->
			cameraEntity = camera.entity
			val position = camera.position
			CullingSnapshot(
				Blocks(level!!.chunkSource, level.minY, level.maxY),
				position.x,
				position.y,
				position.z,
				distance,
				level.entityCount.coerceAtLeast(64),
			)
		}
	}

	fun endFrame() {
		cameraEntity = null
		EntityCulling.submit()
	}

	fun entityCandidate(entity: Entity, box: AABB) {
		val snapshot = EntityCulling.open ?: return
		if (alwaysDrawn(entity)) return
		snapshot.add(entity, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ)
	}

	fun blockEntityCulled(blockEntity: BlockEntity): Boolean {
		EntityCulling.open?.takeIf { EntityCulling.blockEntitiesActive }?.let { snapshot ->
			val renderer = Minecraft.getInstance().blockEntityRenderDispatcher
				.getRenderer<BlockEntity, BlockEntityRenderState>(blockEntity)
			if (renderer != null && !renderer.shouldRenderOffScreen()) {
				val pos = blockEntity.blockPos
				snapshot.addBlock(blockEntity, pos.x, pos.y, pos.z)
			}
		}
		return EntityCulling.blockEntityHidden(blockEntity)
	}

	private fun alwaysDrawn(entity: Entity): Boolean {
		val camera = cameraEntity
		return camera != null && (entity === camera || entity.hasIndirectPassenger(camera) || camera.hasIndirectPassenger(entity)) ||
			Minecraft.getInstance().shouldEntityAppearGlowing(entity) ||
			entity is Guardian && entity.hasActiveAttackTarget() ||
			entity is EndCrystal && entity.beamTarget != null ||
			entity is Leashable && entity.leashHolder != null ||
			EntityCulling.labelsStayVisible && (entity is Player || entity.shouldShowName())
	}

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
			return chunk?.getBlockState(pos.set(x, y, z))?.isSolidRender ?: false
		}
	}
}
