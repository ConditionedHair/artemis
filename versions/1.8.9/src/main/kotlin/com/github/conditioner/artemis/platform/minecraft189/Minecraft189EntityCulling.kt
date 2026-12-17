package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingEngine
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingSnapshot
import com.github.conditioner.artemis.mod.impl.optimizations.culling.CullingWorld
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.ActiveRenderInfo
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher
import net.minecraft.entity.Entity
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.tileentity.TileEntity
import net.minecraft.tileentity.TileEntityBeacon
import net.minecraft.world.chunk.Chunk

/**
 * 1.8.9 side of [CullingEngine]: collects candidates at `RenderGlobal.renderEntities` HEAD and
 * answers the render gates. Render thread only, except [Blocks], which the culling thread reads.
 */
internal object Minecraft189EntityCulling {
	/** Set per `renderEntities` call. OptiFine's shader shadow pass sees from the sun, not the camera. */
	private var shadowPass = false

	private val shadowPassField by lazy {
		listOf("shadersmod.client.Shaders", "net.optifine.shaders.Shaders").firstNotNullOfOrNull { name ->
			runCatching { Class.forName(name).getField("isShadowPass") }.getOrNull()
		}
	}

	fun beforeEntities(viewer: Entity, partialTicks: Float) {
		shadowPass = shadowPassField?.let { runCatching { it.getBoolean(null) }.getOrDefault(false) } ?: false
		if (shadowPass) return
		val mod = OptimizationsMod.instance
		if (mod == null || !mod.entityCullingActive) {
			CullingEngine.clear()
			return
		}
		if (!CullingEngine.wantsSnapshot()) return
		val world = Minecraft.getMinecraft().theWorld ?: return
		val camera = ActiveRenderInfo.projectViewFromEntity(viewer, partialTicks.toDouble())
		val snapshot = CullingSnapshot(
			Blocks(world),
			camera.xCoord,
			camera.yCoord,
			camera.zCoord,
			mod.cullingDistanceBlocks,
			world.loadedEntityList.size + world.loadedTileEntityList.size,
		)
		val labels = mod.nametagsThroughWalls.value && NametagsMod.currentStyle()?.hideAll != true
		for (entity in world.loadedEntityList) {
			if (alwaysDrawn(entity, viewer, labels)) continue
			val box = entity.entityBoundingBox ?: continue
			snapshot.add(entity, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ)
		}
		if (mod.blockEntityCullingActive) {
			val dispatcher = TileEntityRendererDispatcher.instance
			for (blockEntity in world.loadedTileEntityList) {
				// A beacon's beam reaches far beyond its block.
				if (blockEntity is TileEntityBeacon) continue
				if (dispatcher.getSpecialRenderer<TileEntity>(blockEntity) == null) continue
				val pos = blockEntity.pos
				// One block of margin covers double chests, banners and moving pistons.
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
		CullingEngine.submit(snapshot)
	}

	/** `RenderManager.shouldRender`, after vanilla's frustum and distance checks. */
	fun entityVisible(vanilla: Boolean, entity: Entity): Boolean =
		vanilla && (shadowPass || OptimizationsMod.instance?.entityCullingActive != true || !CullingEngine.isCulled(entity))

	/** `TileEntityRendererDispatcher.renderTileEntity` HEAD; true skips the draw. */
	fun blockEntityCulled(blockEntity: TileEntity): Boolean =
		!shadowPass && OptimizationsMod.instance?.blockEntityCullingActive == true && CullingEngine.isCulled(blockEntity)

	/** The camera, what it rides, labels that show through walls, and anything drawn beyond its box. */
	private fun alwaysDrawn(entity: Entity, viewer: Entity, labels: Boolean): Boolean =
		entity === viewer ||
			entity === viewer.ridingEntity ||
			entity === viewer.riddenByEntity ||
			entity.ignoreFrustumCheck ||
			labels && (entity is EntityPlayer || entity.hasCustomName() && entity.alwaysRenderNameTagForRender)

	/** Read on the culling thread. Racy by design: a torn read only shows something it could have hidden. */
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
