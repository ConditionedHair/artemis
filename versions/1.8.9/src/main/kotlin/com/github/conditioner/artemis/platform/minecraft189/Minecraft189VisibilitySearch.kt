package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.SectionFacing
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.SectionGraph
import com.github.conditioner.artemis.mod.impl.optimizations.terrain.SectionVisibilitySearch
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.Queue
import net.minecraft.client.renderer.RenderGlobal
import net.minecraft.client.renderer.ViewFrustum
import net.minecraft.client.renderer.chunk.CompiledChunk
import net.minecraft.client.renderer.chunk.RenderChunk
import net.minecraft.client.renderer.culling.ICamera
import net.minecraft.util.BlockPos
import net.minecraft.util.EnumFacing

/**
 * 1.8.9 side of [SectionVisibilitySearch]. `RenderGlobal.setupTerrain` hands over its seeded queue
 * just before its own search loop; when this drains the queue and fills `renderInfos`, vanilla's loop
 * finds the queue empty. Anything unexpected leaves both untouched, so vanilla searches that frame.
 * Render thread only.
 *
 * Vanilla allocates a `ContainerLocalRenderInformation` and a facing set for every section it
 * reaches. Here each grid slot keeps one entry for its `RenderChunk` and reuses it every frame. Its
 * facing, counter and facing set stay at their start values: only vanilla's search loop reads them,
 * and that loop does not run on frames this search handles.
 */
internal object Minecraft189VisibilitySearch : SectionGraph {
	private val search = SectionVisibilitySearch()
	private val facings = EnumFacing.values()

	private var chunks: Array<RenderChunk?> = emptyArray()
	private var camera: ICamera? = null
	private var columnX = IntArray(0)
	private var rowZ = IntArray(0)

	// The grid as last checked in full: positions only change together, in updateChunkPositions.
	private var checkedChunks: Array<RenderChunk?>? = null
	private var checkedColumns = IntArray(0)
	private var checkedRows = IntArray(0)

	private var compiled = arrayOfNulls<CompiledChunk>(0)
	private var visibilityBits = LongArray(0)

	private var owner: RenderGlobal? = null
	private var entries = arrayOfNulls<Any>(0)
	private var entryChunks = arrayOfNulls<RenderChunk>(0)
	private var entryType: Class<*>? = null
	private var entryChunk: Field? = null
	private var entryConstructor: Constructor<*>? = null

	private var seeds = IntArray(64)
	private val seedEntries = ArrayList<Any?>()
	private val found = ArrayList<Any?>()

	private var facingsMatch: Boolean? = null
	private var reported = false

	/**
	 * Before setupTerrain's queue loop, on both paths that reach it with a filled queue. Leaving
	 * the queue as it is hands the frame to vanilla.
	 */
	fun searchVisibleSections(
		renderGlobal: Any,
		viewFrustum: Any?,
		renderDistance: Int,
		renderInfos: MutableList<Any?>,
		queue: Queue<Any?>,
		renderChunksMany: Boolean,
		camera: Any?,
		cameraChunk: Any?,
	) {
		if (OptimizationsMod.instance?.fastVisibilitySearchActive != true || queue.isEmpty()) return
		if (renderGlobal !is RenderGlobal || viewFrustum !is ViewFrustum || camera !is ICamera || cameraChunk !is BlockPos) return
		val handled = try {
			search(renderGlobal, viewFrustum, renderDistance, queue, renderChunksMany, camera, cameraChunk)
		} catch (failure: Exception) {
			report(failure)
			false
		} catch (failure: LinkageError) {
			report(failure)
			false
		} finally {
			this.camera = null
		}
		if (handled) {
			queue.clear()
			(renderInfos as? ArrayList<Any?>)?.ensureCapacity(renderInfos.size + found.size)
			renderInfos.addAll(found)
		}
		seedEntries.clear()
		found.clear()
	}

	/** Fills [found] with vanilla's renderInfos for this frame, or returns false to leave it to vanilla. */
	private fun search(
		renderGlobal: RenderGlobal,
		viewFrustum: ViewFrustum,
		renderDistance: Int,
		queue: Queue<Any?>,
		renderChunksMany: Boolean,
		camera: ICamera,
		cameraChunk: BlockPos,
	): Boolean {
		if (!facingsMatchCore()) return false
		val sizeX = renderDistance * 2 + 1
		val sizeY = VANILLA_GRID_HEIGHT
		val sizeZ = sizeX
		@Suppress("UNCHECKED_CAST")
		val chunks = (viewFrustum.renderChunks ?: return false) as Array<RenderChunk?>
		if (renderDistance < 0 || chunks.size != sizeX * sizeY * sizeZ) return false
		if (cameraChunk.x and 15 != 0 || cameraChunk.z and 15 != 0) return false
		if (!readGrid(chunks, sizeX, sizeY, sizeZ)) return false
		adopt(renderGlobal, chunks)

		var seedCount = 0
		for (entry in queue) {
			val chunk = entryChunk(entry ?: return false) ?: return false
			val pos = chunk.position
			if (pos.y shr 4 !in 0 until sizeY) return false
			val slot = (Math.floorMod(pos.z shr 4, sizeZ) * sizeY + (pos.y shr 4)) * sizeX + Math.floorMod(pos.x shr 4, sizeX)
			if (chunks[slot] !== chunk) return false
			if (seedCount == seeds.size) seeds = seeds.copyOf(seedCount * 2)
			seeds[seedCount++] = slot
			seedEntries.add(entry)
		}

		this.camera = camera
		val count = search.search(
			sizeX,
			sizeY,
			sizeZ,
			columnX,
			rowZ,
			cameraChunk.x shr 4,
			cameraChunk.z shr 4,
			renderDistance,
			renderChunksMany,
			seeds,
			seedCount,
			this,
		)
		// The queue's seeds come first, as vanilla polls them first; then the sections they reached.
		found.ensureCapacity(count)
		found.addAll(seedEntries)
		val order = search.order
		for (i in seedCount until count) found.add(entry(renderGlobal, order[i]))
		return true
	}

	override fun inFrustum(section: Int): Boolean = camera!!.isBoundingBoxInFrustum(chunks[section]!!.boundingBox)

	override fun visibility(section: Int): Long {
		val data = chunks[section]!!.compiledChunk
		if (compiled[section] === data) return visibilityBits[section]
		var bits = 0L
		for (from in 0 until SectionFacing.COUNT) {
			for (to in 0 until SectionFacing.COUNT) {
				if (data.isVisible(facings[from], facings[to])) bits = bits or (1L shl (from * SectionFacing.COUNT + to))
			}
		}
		compiled[section] = data
		visibilityBits[section] = bits
		return bits
	}

	/**
	 * Reads each column's X and each row's Z from the grid's first layer, and checks every slot
	 * against them whenever they or the grid change. ViewFrustum gives a whole column one X, a whole
	 * row one Z and each layer Y `16 * layer`, and stores each section in the slot its position wraps to.
	 */
	private fun readGrid(chunks: Array<RenderChunk?>, sizeX: Int, sizeY: Int, sizeZ: Int): Boolean {
		if (columnX.size != sizeX) columnX = IntArray(sizeX)
		if (rowZ.size != sizeZ) rowZ = IntArray(sizeZ)
		for (x in 0 until sizeX) {
			val blockX = (chunks[x] ?: return false).position.x
			if (blockX and 15 != 0) return false
			columnX[x] = blockX shr 4
		}
		for (z in 0 until sizeZ) {
			val blockZ = (chunks[z * sizeY * sizeX] ?: return false).position.z
			if (blockZ and 15 != 0) return false
			rowZ[z] = blockZ shr 4
		}
		if (chunks === checkedChunks && columnX.contentEquals(checkedColumns) && rowZ.contentEquals(checkedRows)) return true
		checkedChunks = null
		for (x in 0 until sizeX) if (Math.floorMod(columnX[x], sizeX) != x) return false
		for (z in 0 until sizeZ) if (Math.floorMod(rowZ[z], sizeZ) != z) return false
		var slot = 0
		for (z in 0 until sizeZ) {
			for (y in 0 until sizeY) {
				for (x in 0 until sizeX) {
					val pos = (chunks[slot++] ?: return false).position
					if (pos.x != columnX[x] shl 4 || pos.y != y shl 4 || pos.z != rowZ[z] shl 4) return false
				}
			}
		}
		checkedChunks = chunks
		checkedColumns = columnX.copyOf()
		checkedRows = rowZ.copyOf()
		return true
	}

	/** A new grid (render distance change, F3+A, new world) drops every cached entry and visibility. */
	private fun adopt(renderGlobal: RenderGlobal, chunks: Array<RenderChunk?>) {
		if (chunks === this.chunks && renderGlobal === owner) return
		this.chunks = chunks
		owner = renderGlobal
		compiled = arrayOfNulls(chunks.size)
		visibilityBits = LongArray(chunks.size)
		entries = arrayOfNulls(chunks.size)
		entryChunks = arrayOfNulls(chunks.size)
	}

	private fun entry(renderGlobal: RenderGlobal, section: Int): Any {
		val chunk = chunks[section]!!
		if (entryChunks[section] === chunk) return entries[section]!!
		val entry = entryConstructor!!.newInstance(renderGlobal, chunk, null, 0)
		entries[section] = entry
		entryChunks[section] = chunk
		return entry
	}

	/**
	 * `RenderGlobal$ContainerLocalRenderInformation`, found from a queued entry by its member types so
	 * that no obfuscated name is needed: one RenderChunk field and a (RenderGlobal, RenderChunk,
	 * EnumFacing, int) constructor.
	 */
	private fun entryChunk(entry: Any): RenderChunk? {
		if (entry.javaClass !== entryType) {
			val type = entry.javaClass
			val field = type.declaredFields.filter { !Modifier.isStatic(it.modifiers) && it.type == RenderChunk::class.java }
				.singleOrNull() ?: return null
			val constructor = type.declaredConstructors.filter {
				it.parameterTypes.contentEquals(
					arrayOf(RenderGlobal::class.java, RenderChunk::class.java, EnumFacing::class.java, Int::class.javaPrimitiveType)
				)
			}.singleOrNull() ?: return null
			field.isAccessible = true
			constructor.isAccessible = true
			entryType = type
			entryChunk = field
			entryConstructor = constructor
			entries.fill(null)
			entryChunks.fill(null)
		}
		return entryChunk!!.get(entry) as? RenderChunk
	}

	/** The core search hard-codes Minecraft's facing order, opposites and offsets; check them once. */
	private fun facingsMatchCore(): Boolean =
		facingsMatch ?: (facings.size == SectionFacing.COUNT && facings.indices.all { i ->
			val facing = facings[i]
			facing.ordinal == i &&
				facing.opposite === facings[i xor 1] &&
				facing.frontOffsetX == SectionFacing.offsetX[i] &&
				facing.frontOffsetY == SectionFacing.offsetY[i] &&
				facing.frontOffsetZ == SectionFacing.offsetZ[i]
		}).also { facingsMatch = it }

	private fun report(failure: Throwable) {
		if (reported) return
		reported = true
		System.err.println("[Artemis] Fast visibility search failed, using vanilla's search: $failure")
	}

	/** ViewFrustum.setCountChunksXYZ: always sixteen layers. */
	private const val VANILLA_GRID_HEIGHT = 16
}
