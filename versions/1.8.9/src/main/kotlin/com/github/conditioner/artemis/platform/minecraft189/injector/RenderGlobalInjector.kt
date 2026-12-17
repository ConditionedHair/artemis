package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ChunkBuilding
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189VisibilitySearch
import java.util.Queue
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Entity culling collects its candidates once per entity pass, before any entity is drawn;
 * setupTerrain can queue the camera's own section instead of rebuilding it inline, and can hand its
 * section visibility search to the allocation-free one in core.
 */
@Hook("net/minecraft/client/renderer/RenderGlobal")
internal object RenderGlobalInjector : Injector() {
	private const val RENDER_GLOBAL = "net/minecraft/client/renderer/RenderGlobal"
	private const val DISPATCHER = "net/minecraft/client/renderer/chunk/ChunkRenderDispatcher"
	private const val IN_CHUNK_DESC =
		"(Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;)Z"
	private const val UPDATE_NOW_DESC = "(Lnet/minecraft/client/renderer/chunk/RenderChunk;)Z"
	private const val MINECRAFT = "net/minecraft/client/Minecraft"
	private const val SETUP_TERRAIN_DESC =
		"(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/renderer/culling/ICamera;IZ)V"
	private const val OFFSET_DESC =
		"(Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/EnumFacing;)" +
			"Lnet/minecraft/client/renderer/chunk/RenderChunk;"
	private const val QUEUE = "java/util/Queue"
	private const val SEARCH_DESC =
		"(Ljava/lang/Object;Ljava/lang/Object;ILjava/util/List;Ljava/util/Queue;ZLjava/lang/Object;Ljava/lang/Object;)V"

	/** setupTerrain's ICamera parameter: this, Entity, double (two slots), ICamera. */
	private const val CAMERA_VAR = 4

	@Modify(
		name = "renderEntities",
		desc = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;F)V",
	)
	fun renderEntities(method: MethodNode) {
		if (hasCallback(method, "cullingBeforeEntities")) return
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(FLOAD, 3))
			add(callback("cullingBeforeEntities", "(Ljava/lang/Object;F)V"))
		})
	}

	/**
	 * Async nearby rebuilds: vanilla rebuilds a dirty section that contains the camera on the render
	 * thread (`updateChunkNow` under "build near") and queues every other one in `chunksToUpdate`. The
	 * `isPositionInRenderChunk` result is filtered so that, while active, those sections take the
	 * queued path too.
	 */
	@Modify(
		name = "setupTerrain",
		desc = "(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/renderer/culling/ICamera;IZ)V",
	)
	fun setupTerrain(method: MethodNode) {
		if (hasCallback(method, "rebuildNearbyNow")) return
		val renderGlobal = hookSymbols[RENDER_GLOBAL]
		val inChunk = hookSymbols.method(RENDER_GLOBAL, "isPositionInRenderChunk", IN_CHUNK_DESC)
		val updateNow = hookSymbols.method(DISPATCHER, "updateChunkNow", UPDATE_NOW_DESC)
		val dispatcher = hookSymbols[DISPATCHER]
		val chunksToUpdate = hookSymbols.field(RENDER_GLOBAL, "chunksToUpdate")
		val tests = method.instructions.filterIsInstance<MethodInsnNode>().filter {
			it.owner == renderGlobal && it.name == inChunk && it.desc == hookSymbols.descriptor(IN_CHUNK_DESC)
		}
		require(tests.size == 1) {
			"Expected one isPositionInRenderChunk call in RenderGlobal.setupTerrain, found ${tests.size}"
		}
		val test = tests.single()
		val branch = generateSequence(test.next) { it.next }.first { it.opcode >= 0 }
		require(branch is JumpInsnNode && branch.opcode == IFEQ) {
			"RenderGlobal.setupTerrain no longer branches on isPositionInRenderChunk"
		}
		// Taken branch: chunksToUpdate.add. Fall-through, before that target: updateChunkNow.
		val inline = generateSequence(branch.next) { it.next }.takeWhile { it !== branch.label }.toList()
		require(inline.any { it is MethodInsnNode && it.owner == dispatcher && it.name == updateNow }) {
			"RenderGlobal.setupTerrain no longer rebuilds the camera's section with updateChunkNow"
		}
		val queued = generateSequence(branch.label.next) { it.next }.first { it.opcode >= 0 }
		require(queued is VarInsnNode && queued.opcode == ALOAD && queued.`var` == 0 &&
			queued.next.let { it is FieldInsnNode && it.opcode == GETFIELD && it.owner == renderGlobal && it.name == chunksToUpdate }) {
			"RenderGlobal.setupTerrain no longer queues other sections in chunksToUpdate"
		}
		method.instructions.insert(test, callback("rebuildNearbyNow", "(Z)Z"))
	}

	/**
	 * Fast visibility search. setupTerrain seeds a queue (the camera's section, or with the camera
	 * above or below the world a whole layer of sections) and jumps forward to its loop, which polls
	 * the queue into `renderInfos` and queues each section's visible, in-frustum neighbours. Before
	 * both forward jumps, the seeded queue, `renderChunksMany`, the camera and its chunk position are
	 * offered to [Minecraft189VisibilitySearch]. When it drains the queue, vanilla's loop runs zero
	 * times; otherwise the loop runs unchanged. The path that adds the start section straight to
	 * `renderInfos` falls into the loop with an empty queue and is left alone.
	 */
	@Modify(name = "setupTerrain", desc = SETUP_TERRAIN_DESC)
	fun visibilitySearch(method: MethodNode) {
		if (hasCallback(method, "searchVisibleSections")) return
		val renderGlobal = hookSymbols[RENDER_GLOBAL]
		val insns = method.instructions.toArray().asList()
		fun index(insn: AbstractInsnNode) = insns.indexOf(insn)
		fun queueCall(name: String) = insns.filter {
			it is MethodInsnNode && it.opcode == INVOKEINTERFACE && it.owner == QUEUE && it.name == name
		}

		// while (!queue.isEmpty()) { info = queue.poll(); ... }
		val isEmpty = queueCall("isEmpty").singleOrNull()
		val poll = queueCall("poll").singleOrNull()
		require(isEmpty != null && poll != null) { "RenderGlobal.setupTerrain no longer has one queue loop" }
		val queueLoad = isEmpty.previousReal()
		require(queueLoad is VarInsnNode && queueLoad.opcode == ALOAD) { "setupTerrain's loop no longer tests a local queue" }
		val queueVar = queueLoad.`var`
		val pollLoad = poll.previousReal()
		require(pollLoad is VarInsnNode && pollLoad.opcode == ALOAD && pollLoad.`var` == queueVar && index(poll) > index(isEmpty)) {
			"setupTerrain's loop no longer polls the queue it tests"
		}
		val head = generateSequence(queueLoad.previous) { it.previous }.first { it !is FrameNode && it !is LineNumberNode }
		require(head is LabelNode) { "setupTerrain's queue loop has no head label" }
		val entries = insns.filterIsInstance<JumpInsnNode>().filter { it.label === head }
		val forward = entries.filter { index(it) < index(head) }
		val backward = entries.filter { index(it) > index(head) }
		require(forward.size == 2 && forward.all { it.opcode == GOTO } && backward.size == 1 && backward.single().opcode == GOTO) {
			"setupTerrain's queue loop is entered by ${forward.size} jumps and repeated by ${backward.size}; expected 2 and 1"
		}
		val loopEnd = index(backward.single())

		// queue = Lists.newLinkedList(); renderInfos = Lists.newArrayList(); many = mc.renderChunksMany
		val queueStores = insns.filter { it is VarInsnNode && it.opcode == ASTORE && it.`var` == queueVar && index(it) < index(head) }
		require(queueStores.size == 1 && queueStores.single().previousReal().let { it is MethodInsnNode && it.name == "newLinkedList" }) {
			"setupTerrain no longer creates its queue with Lists.newLinkedList"
		}
		val infoField = hookSymbols.field(RENDER_GLOBAL, "renderInfos")
		val infoStores = insns.filter { it is FieldInsnNode && it.opcode == PUTFIELD && it.owner == renderGlobal && it.name == infoField }
		require(infoStores.size == 1) { "Expected one renderInfos store in setupTerrain, found ${infoStores.size}" }
		val manyField = hookSymbols.field(MINECRAFT, "renderChunksMany")
		val manyReads = insns.filter {
			it is FieldInsnNode && it.opcode == GETFIELD && it.owner == hookSymbols[MINECRAFT] && it.name == manyField
		}
		require(manyReads.size == 1) { "Expected one renderChunksMany read in setupTerrain, found ${manyReads.size}" }
		val manyStore = manyReads.single().nextReal()
		require(manyStore is VarInsnNode && manyStore.opcode == ISTORE) { "setupTerrain no longer keeps renderChunksMany in a local" }
		val manyVar = manyStore.`var`

		// getRenderChunkOffset(cameraChunk, renderChunk, facing), called only inside the loop.
		val offsetName = hookSymbols.method(RENDER_GLOBAL, "getRenderChunkOffset", OFFSET_DESC)
		val offsets = insns.filter {
			it is MethodInsnNode && it.owner == renderGlobal && it.name == offsetName && it.desc == hookSymbols.descriptor(OFFSET_DESC)
		}
		require(offsets.size == 1 && index(offsets.single()) in index(head)..loopEnd) {
			"Expected one getRenderChunkOffset call inside setupTerrain's queue loop, found ${offsets.size}"
		}
		val chunkLoad = offsets.single().previousReal()?.previousReal()?.previousReal()
		require(chunkLoad is VarInsnNode && chunkLoad.opcode == ALOAD && chunkLoad.previousReal().let { it is VarInsnNode && it.`var` == 0 }) {
			"setupTerrain no longer passes a local chunk position to getRenderChunkOffset"
		}
		val chunkVar = chunkLoad.`var`

		// Everything the callback reads must be final before the first jump and stay so through the loop.
		val first = forward.minOf { index(it) }
		val last = forward.maxOf { index(it) }
		require(index(queueStores.single()) < first && index(infoStores.single()) < first && index(manyStore) < first) {
			"setupTerrain no longer prepares its queue, renderInfos and renderChunksMany before its search"
		}
		require(insns.any { it is VarInsnNode && it.opcode == ASTORE && it.`var` == chunkVar && index(it) < first }) {
			"setupTerrain no longer computes the camera's chunk position before its search"
		}
		val rewritten = buildList {
			insns.subList(first, loopEnd + 1).filterTo(this) {
				it is VarInsnNode && it.opcode in ISTORE..ASTORE && it.`var` in setOf(queueVar,
					this@RenderGlobalInjector.CAMERA_VAR, chunkVar)
			}
			insns.subList(last, loopEnd + 1).filterTo(this) { it is VarInsnNode && it.opcode == ISTORE && it.`var` == manyVar }
			insns.subList(first, loopEnd + 1).filterTo(this) { it is FieldInsnNode && it.opcode == PUTFIELD && it.name == infoField }
		}
		require(rewritten.isEmpty()) { "setupTerrain reassigns a search input after the search starts" }

		val viewFrustum = hookSymbols.field(RENDER_GLOBAL, "viewFrustum")
		val distance = hookSymbols.field(RENDER_GLOBAL, "renderDistanceChunks")
		for (jump in forward) {
			method.instructions.insertBefore(jump, InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 0))
				add(FieldInsnNode(GETFIELD, renderGlobal, viewFrustum, hookSymbols.descriptor("Lnet/minecraft/client/renderer/ViewFrustum;")))
				add(VarInsnNode(ALOAD, 0))
				add(FieldInsnNode(GETFIELD, renderGlobal, distance, "I"))
				add(VarInsnNode(ALOAD, 0))
				add(FieldInsnNode(GETFIELD, renderGlobal, infoField, "Ljava/util/List;"))
				add(VarInsnNode(ALOAD, queueVar))
				add(VarInsnNode(ILOAD, manyVar))
				add(VarInsnNode(ALOAD, CAMERA_VAR))
				add(VarInsnNode(ALOAD, chunkVar))
				add(callback("searchVisibleSections", SEARCH_DESC))
			})
		}
	}

	/** Before setupTerrain's queue loop; draining the queue replaces vanilla's search for the frame. */
	@JvmStatic
	fun searchVisibleSections(
		renderGlobal: Any?,
		viewFrustum: Any?,
		renderDistance: Int,
		renderInfos: MutableList<Any?>?,
		queue: Queue<Any?>?,
		renderChunksMany: Boolean,
		camera: Any?,
		cameraChunk: Any?,
	) {
		if (renderGlobal == null || renderInfos == null || queue == null) return
		Minecraft189VisibilitySearch.searchVisibleSections(
			renderGlobal,
			viewFrustum,
			renderDistance,
			renderInfos,
			queue,
			renderChunksMany,
			camera,
			cameraChunk,
		)
	}

	private fun AbstractInsnNode.nextReal(): AbstractInsnNode? = generateSequence(next) { it.next }.firstOrNull { it.opcode >= 0 }

	private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
		generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }

	/** After `isPositionInRenderChunk` in setupTerrain; false sends the section to `chunksToUpdate`. */
	@JvmStatic
	fun rebuildNearbyNow(containsCamera: Boolean): Boolean = Minecraft189ChunkBuilding.rebuildNearbyNow(containsCamera)

	/** renderEntities HEAD. */
	@JvmStatic
	fun cullingBeforeEntities(viewer: Any, partialTicks: Float) =
		Minecraft189EntityCulling.beforeEntities(viewer as Entity, partialTicks)
}
