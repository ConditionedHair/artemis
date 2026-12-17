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

/**
 * The region terrain renderer, milestone 2 (`docs/RENDERER.md`): section meshes live in shared
 * region pages instead of one vertex buffer or display list per section and layer, with positions
 * rewritten to be relative to their region on upload. Each layer is drawn as [DrawRuns]: per run one
 * page, one translate to its region and one `glMultiDrawArrays`, in vanilla's section order. Render
 * thread only.
 *
 * The mode is latched when `RenderGlobal.loadRenderers` starts, which also empties every page. Each
 * frame, before `setupTerrain`, a gate that no longer matches the latch reloads the renderers, so
 * vanilla's buffers are rebuilt for vanilla mode and pages for region mode; nothing ever draws from a
 * half-built mode. While region mode is latched vanilla's per-section buffers stay empty.
 */
internal object Minecraft189RegionRenderer {
	private val logger = LogManager.getLogger("Artemis Region Renderer")
	private val layers = EnumWorldBlockLayer.values()

	/** `DefaultVertexFormats.BLOCK`: position, colour, atlas UV, lightmap UV. */
	private const val STRIDE = 28
	private const val GL_QUADS = 7

	private var store: RegionStore? = null
	private var builder: DrawListBuilder? = null
	private val runs = DrawRuns()

	/** The camera position vanilla last gave `renderContainer.initialize`, in world blocks. */
	private var cameraX = 0.0
	private var cameraY = 0.0
	private var cameraZ = 0.0

	/** Region-relative copy of the mesh being uploaded; grows, never shrinks. */
	private var scratch: ByteBuffer = BufferUtils.createByteBuffer(64 * 1024)

	/** One run's draws for `glMultiDrawArrays`; grow, never shrink. */
	private var firsts: IntBuffer = BufferUtils.createIntBuffer(256)
	private var counts: IntBuffer = BufferUtils.createIntBuffer(256)

	/**
	 * `glMultiDrawArrays` from OpenGL 1.4; without it each run is a `glDrawArrays` loop.
	 * `-Dartemis.terrain.multiDraw=false` forces the loop, to measure what multi-draw saves.
	 */
	private val multiDraw: Boolean by lazy {
		System.getProperty("artemis.terrain.multiDraw") != "false" && try {
			GLContext.getCapabilities().OpenGL14
		} catch (failure: Exception) {
			false
		} catch (failure: LinkageError) {
			false
		}
	}

	/** True while the renderers were last loaded in region mode. */
	private var latched = false

	/** One layer's sections, in vanilla's draw order, between its walk and its draw. */
	private val drawList = ArrayList<RenderChunk>()

	/** Sections whose GL resources vanilla deleted; uploads still queued for them are dropped. */
	private val deleted: MutableSet<RenderChunk> = Collections.newSetFromMap(WeakHashMap())

	private var capable: Boolean? = null
	private var reportedFailure = false

	/** The setting's gate plus what core cannot check: a GL 1.5 context with `glMultiDrawArrays`. */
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

	/** `RenderGlobal.loadRenderers` HEAD: empty every page and latch the mode for the new frustum. */
	fun beforeLoadRenderers() {
		store?.clear()
		drawList.clear()
		latched = wanted()
	}

	/** `RenderGlobal.setupTerrain` HEAD: reload on the game thread when the gate left the latched mode. */
	fun beforeSetupTerrain(renderGlobal: RenderGlobal) {
		if (wanted() != latched) renderGlobal.loadRenderers()
	}

	/** Stands in for `renderContainer.initialize` in `setupTerrain`, recording the camera it is given. */
	fun initializeContainer(container: ChunkRenderContainer, x: Double, y: Double, z: Double) {
		cameraX = x
		cameraY = y
		cameraZ = z
		container.initialize(x, y, z)
	}

	/** Stands in for `renderContainer.addRenderChunk` in `renderBlockLayer`'s walk. */
	fun addRenderChunk(container: ChunkRenderContainer, chunk: RenderChunk, layer: EnumWorldBlockLayer) {
		if (latched) drawList.add(chunk) else container.addRenderChunk(chunk, layer)
	}

	/**
	 * Before `renderBlockLayer`'s private draw. Region mode draws the walked sections here and
	 * returns true so vanilla's draw is skipped; vanilla mode returns false.
	 */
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

	/**
	 * The same state changes as vanilla's VBO path (`RenderGlobal.renderBlockLayer` with
	 * `VboRenderList`), but per run rather than per section: bind the run's page, set the four
	 * pointers, translate once to its region and draw every section in it with one call. Vanilla's
	 * per-section `1.000001` seam-hiding scale is not applied.
	 */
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

		// Even with nothing to draw, leave the state vanilla's path leaves (it resets the colour cache).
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

		// Vanilla disables the arrays in DefaultVertexFormats.BLOCK's element order.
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

	/** Draws [run]'s sections from the bound page, in order. */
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

	/** `VboRenderList.setupArrayPointers`, relative to the bound page. */
	private fun setupArrayPointers() {
		GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L)
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 12L)
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 16L)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit)
		GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 24L)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
	}

	/**
	 * `ChunkRenderDispatcher.uploadChunk` on the render thread, before vanilla's own upload. Region
	 * mode copies the mesh into its section's region and returns true, so vanilla skips its vertex
	 * buffer or display list; vanilla mode returns false.
	 */
	fun upload(layer: EnumWorldBlockLayer, renderer: WorldRenderer, chunk: RenderChunk, compiled: CompiledChunk): Boolean {
		if (!latched) return false
		if (chunk in deleted) return true
		try {
			val stride = renderer.vertexFormat.nextOffset
			check(stride == STRIDE) { "Expected $STRIDE-byte block vertices, got $stride" }
			// duplicate() resets the byte order; the builder writes native-order floats.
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

	/** `RenderChunk.deleteGlResources` HEAD: free the section's pages and drop late uploads for it. */
	fun deleteSection(chunk: RenderChunk) {
		deleted.add(chunk)
		store?.remove(chunk)
	}

	/** Each page is one vertex buffer, filled with `glBufferSubData`; `GL_ARRAY_BUFFER` is left at 0. */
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
