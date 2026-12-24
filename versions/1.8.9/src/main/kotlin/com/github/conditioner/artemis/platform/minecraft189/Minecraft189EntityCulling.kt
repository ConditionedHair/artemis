package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingSnapshot
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingWorld
import com.github.conditioner.artemis.mod.impl.optimizations.culling.EntityCulling
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.tileentity.TileEntity
import net.minecraft.tileentity.TileEntityBeacon
import net.minecraft.world.chunk.Chunk

internal object Minecraft189EntityCulling {
	fun beforeEntities(viewer: Entity, partialTicks: Float) {
		val world: WorldClient? = Minecraft.getMinecraft().theWorld
		EntityCulling.begin(world != null) { distance ->
			val camera = ActiveRenderInfo.projectViewFromEntity(viewer, partialTicks.toDouble())
			CullingSnapshot(
				Blocks(world!!),
				camera.xCoord,
				camera.yCoord,
				camera.zCoord,
				distance,
				world.loadedEntityList.size + world.loadedTileEntityList.size,
			)
		}
		val snapshot = EntityCulling.open ?: return
		for (entity in world!!.loadedEntityList) {
			if (alwaysDrawn(entity, viewer)) continue
			val box = entity.entityBoundingBox ?: continue
			snapshot.add(entity, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ)
		}
		if (EntityCulling.blockEntitiesActive) {
			val dispatcher = TileEntityRendererDispatcher.instance
			for (blockEntity in world.loadedTileEntityList) {
				if (blockEntity is TileEntityBeacon) continue
				if (dispatcher.getSpecialRenderer<TileEntity>(blockEntity) == null) continue
				val pos = blockEntity.pos
				snapshot.addBlock(blockEntity, pos.x, pos.y, pos.z)
			}
		}
		EntityCulling.submit()
	}

	private fun alwaysDrawn(entity: Entity, viewer: Entity): Boolean =
		entity === viewer ||
			entity === viewer.ridingEntity ||
			entity === viewer.riddenByEntity ||
			entity.ignoreFrustumCheck ||
			EntityCulling.labelsStayVisible && (entity is EntityPlayer || entity.hasCustomName() && entity.alwaysRenderNameTagForRender)

	private class Blocks(private val world: WorldClient) : CullingWorld {
		private var chunk: Chunk? = null
		private var chunkX = 0
		private var chunkZ = 0

		override fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean {
			if (chunk != null && this.chunkX == chunkX && this.chunkZ == chunkZ) return true
			chunk = null
			val loaded = world.getChunkFromChunkCoords(chunkX, chunkZ)
			if (loaded.isEmpty) return false
			chunk = loaded
			this.chunkX = chunkX
			this.chunkZ = chunkZ
			return true
		}

		override fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean {
			if (y !in 0..255) return false
			val block = chunk?.getBlock(x and 15, y, z and 15) ?: return false
			return block.isOpaqueCube && block.isFullCube
		}
	}
}
