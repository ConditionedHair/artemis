package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.DrawListBuilder
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.DrawRuns
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.PageBuffers
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.RegionStore
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.RegionVertices
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.IntBuffer
import java.util.Collections
import java.util.WeakHashMap
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.ChunkRenderContainer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.RenderGlobal
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.chunk.CompiledChunk
import net.minecraft.client.renderer.chunk.RenderChunk
import net.minecraft.util.EnumWorldBlockLayer
import org.apache.logging.log4j.LogManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GLContext

internal object Minecraft189RegionRenderer {
	private val logger = LogManager.getLogger("Artemis Region Renderer")
	private val layers = EnumWorldBlockLayer.values()

	private const val STRIDE = 28
	private const val GL_QUADS = 7

	private var store: RegionStore? = null
	private var builder: DrawListBuilder? = null
	private val runs = DrawRuns()

	private var cameraX = 0.0
	private var cameraY = 0.0
	private var cameraZ = 0.0

	private var scratch: ByteBuffer = BufferUtils.createByteBuffer(64 * 1024)

	private var firsts: IntBuffer = BufferUtils.createIntBuffer(256)
	private var counts: IntBuffer = BufferUtils.createIntBuffer(256)

	private val multiDraw: Boolean by lazy {
		System.getProperty("artemis.terrain.multiDraw") != "false" && try {
			GLContext.getCapabilities().OpenGL14
		} catch (failure: Exception) {
			false
		} catch (failure: LinkageError) {
			false
		}
	}

	private var latched = false

	private val drawList = ArrayList<RenderChunk>()

	private val deleted: MutableSet<RenderChunk> = Collections.newSetFromMap(WeakHashMap())

	private var capable: Boolean? = null
	private var reportedFailure = false

	private fun wanted(): Boolean = OptimizationsMod.instance?.terrainRendererActive == true && capable()

	private fun capable(): Boolean =
		capable ?: try {
			val caps = GLContext.getCapabilities()
			caps.OpenGL15 && (caps.OpenGL14 || caps.GL_EXT_multi_draw_arrays)
		} catch (failure: Exception) {
			logger.warn("Could not read OpenGL capabilities; the region renderer stays off", failure)
			false
		} catch (failure: LinkageError) {
			logger.warn("Could not read OpenGL capabilities; the region renderer stays off", failure)
			false
		}.also {
			capable = it
			if (!it) logger.info("This OpenGL context lacks 1.5 buffers or glMultiDrawArrays; the region renderer stays off")
		}

	fun beforeLoadRenderers() {
		store?.clear()
		drawList.clear()
		latched = wanted()
	}

	fun beforeSetupTerrain(renderGlobal: RenderGlobal) {
		if (wanted() != latched) renderGlobal.loadRenderers()
	}

	fun initializeContainer(container: ChunkRenderContainer, x: Double, y: Double, z: Double) {
		cameraX = x
		cameraY = y
		cameraZ = z
		container.initialize(x, y, z)
	}

	fun addRenderChunk(container: ChunkRenderContainer, chunk: RenderChunk, layer: EnumWorldBlockLayer) {
		if (latched) drawList.add(chunk) else container.addRenderChunk(chunk, layer)
	}

	@Suppress("UNUSED_PARAMETER")
	fun drawLayer(container: ChunkRenderContainer, layer: EnumWorldBlockLayer): Boolean {
		if (!latched) return false
		try {
			draw(layer)
		} finally {
			drawList.clear()
		}
		return true
	}

	private fun draw(layer: EnumWorldBlockLayer) {
		val store = store
		val runCount = if (store == null) {
			0
		} else {
			val builder = builder ?: DrawListBuilder(store).also { builder = it }
			builder.begin(layer.ordinal, cameraX, cameraY, cameraZ)
			for (chunk in drawList) builder.add(chunk, chunk.compiledChunk)
			builder.finish(runs)
			runs.size
		}

		val entityRenderer = Minecraft.getMinecraft().entityRenderer
		entityRenderer.enableLightmap()
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit)
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glEnableClientState(GL11.GL_COLOR_ARRAY)

		for (run in 0 until runCount) {
			OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, runs.page(run))
			setupArrayPointers()
			GlStateManager.pushMatrix()
			GlStateManager.translate(runs.originX(run), runs.originY(run), runs.originZ(run))
			drawRun(run)
			GlStateManager.popMatrix()
		}
		OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0)
		GlStateManager.resetColor()

		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
		GL11.glDisableClientState(GL11.GL_COLOR_ARRAY)
		GlStateManager.resetColor()
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit)
		GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		entityRenderer.disableLightmap()
	}

	private fun drawRun(run: Int) {
		val start = runs.start(run)
		val length = runs.length(run)
		if (length == 1 || !multiDraw) {
			for (i in start until start + length) GL11.glDrawArrays(GL_QUADS, runs.firsts[i], runs.counts[i])
			return
		}
		if (firsts.capacity() < length) {
			val capacity = Integer.highestOneBit(length - 1) shl 1
			firsts = BufferUtils.createIntBuffer(capacity)
			counts = BufferUtils.createIntBuffer(capacity)
		}
		firsts.clear()
		firsts.put(runs.firsts, start, length).flip()
		counts.clear()
		counts.put(runs.counts, start, length).flip()
		GL14.glMultiDrawArrays(GL_QUADS, firsts, counts)
	}

	private fun setupArrayPointers() {
		GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L)
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 12L)
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 16L)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit)
		GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 24L)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
	}

	fun upload(layer: EnumWorldBlockLayer, renderer: WorldRenderer, chunk: RenderChunk, compiled: CompiledChunk): Boolean {
		if (!latched) return false
		if (chunk in deleted) return true
		try {
			val stride = renderer.vertexFormat.nextOffset
			check(stride == STRIDE) { "Expected $STRIDE-byte block vertices, got $stride" }
			val data = renderer.byteBuffer.duplicate().order(ByteOrder.nativeOrder())
			data.clear()
			data.limit(renderer.vertexCount * STRIDE)
			val pos = chunk.position
			val sectionX = pos.x shr 4
			val sectionY = pos.y shr 4
			val sectionZ = pos.z shr 4
			val bytes = data.remaining()
			if (scratch.capacity() < bytes) scratch = BufferUtils.createByteBuffer(Integer.highestOneBit(bytes - 1) shl 1)
			RegionVertices.copyRegionRelative(
				data,
				scratch,
				STRIDE,
				RegionStore.sectionOffsetX(sectionX).toFloat(),
				RegionStore.sectionOffsetY(sectionY).toFloat(),
				RegionStore.sectionOffsetZ(sectionZ).toFloat(),
			)
			val store = store ?: RegionStore(GlPageBuffers, layers.size, STRIDE).also { store = it }
			store.place(chunk, sectionX, sectionY, sectionZ, layer.ordinal, compiled, scratch)
		} catch (failure: Exception) {
			if (!reportedFailure) {
				reportedFailure = true
				logger.error("Could not store a section mesh; it will not draw until rebuilt", failure)
			}
		}
		return true
	}

	fun deleteSection(chunk: RenderChunk) {
		deleted.add(chunk)
		store?.remove(chunk)
	}

	private object GlPageBuffers : PageBuffers {
		override fun create(bytes: Int): Int {
			val buffer = GL15.glGenBuffers()
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer)
			GL15.glBufferData(GL15.GL_ARRAY_BUFFER, bytes.toLong(), GL15.GL_DYNAMIC_DRAW)
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
			return buffer
		}

		override fun write(page: Int, offset: Int, data: ByteBuffer) {
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, page)
			GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, offset.toLong(), data)
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
		}

		override fun delete(page: Int) = GL15.glDeleteBuffers(page)
	}
}
