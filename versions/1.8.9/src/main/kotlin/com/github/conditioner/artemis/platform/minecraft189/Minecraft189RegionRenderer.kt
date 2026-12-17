package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.PageBuffers
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.render.RegionStore
import java.nio.ByteBuffer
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
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GLContext

/**
 * Milestone 1 of the region terrain renderer (`docs/RENDERER.md`): section meshes live in shared
 * region pages instead of one vertex buffer or display list per section and layer, and are drawn
 * one section at a time with vanilla's own transforms, pointers and order. Render thread only.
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

	/** True while the renderers were last loaded in region mode. */
	private var latched = false

	/** One layer's sections, in vanilla's order, between its walk and its draw. */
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

	/** Stands in for `renderContainer.addRenderChunk` in `renderBlockLayer`'s walk. */
	fun addRenderChunk(container: ChunkRenderContainer, chunk: RenderChunk, layer: EnumWorldBlockLayer) {
		if (latched) drawList.add(chunk) else container.addRenderChunk(chunk, layer)
	}

	/**
	 * Before `renderBlockLayer`'s private draw. Region mode draws the walked sections here and
	 * returns true so vanilla's draw is skipped; vanilla mode returns false.
	 */
	fun drawLayer(container: ChunkRenderContainer, layer: EnumWorldBlockLayer): Boolean {
		if (!latched) return false
		try {
			draw(container, layer)
		} finally {
			drawList.clear()
		}
		return true
	}

	/**
	 * The same state changes as vanilla's VBO path (`RenderGlobal.renderBlockLayer` with
	 * `VboRenderList`), with each section's buffer and first vertex taken from its page.
	 */
	private fun draw(container: ChunkRenderContainer, layer: EnumWorldBlockLayer) {
		val entityRenderer = Minecraft.getMinecraft().entityRenderer
		entityRenderer.enableLightmap()
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit)
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glEnableClientState(GL11.GL_COLOR_ARRAY)

		val store = store
		if (store != null) {
			val index = layer.ordinal
			var bound = 0
			for (chunk in drawList) {
				val allocation = store.current(chunk, index, chunk.compiledChunk) ?: continue
				GlStateManager.pushMatrix()
				container.preRenderChunk(chunk)
				chunk.multModelviewMatrix()
				if (allocation.buffer != bound) {
					bound = allocation.buffer
					OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, bound)
					setupArrayPointers()
				}
				GL11.glDrawArrays(GL_QUADS, allocation.offset / STRIDE, allocation.bytes / STRIDE)
				GlStateManager.popMatrix()
			}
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
			val data = renderer.byteBuffer.duplicate()
			data.clear()
			data.limit(renderer.vertexCount * STRIDE)
			val pos = chunk.position
			val store = store ?: RegionStore(GlPageBuffers, layers.size, STRIDE).also { store = it }
			store.place(chunk, pos.x shr 4, pos.y shr 4, pos.z shr 4, layer.ordinal, compiled, data)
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
