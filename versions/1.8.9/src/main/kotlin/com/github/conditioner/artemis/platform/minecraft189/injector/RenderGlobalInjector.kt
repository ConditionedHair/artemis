package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ChunkBuilding
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Entity culling collects its candidates once per entity pass, before any entity is drawn, and
 * setupTerrain can queue the camera's own section instead of rebuilding it inline.
 */
@Hook("net/minecraft/client/renderer/RenderGlobal")
internal object RenderGlobalInjector : Injector() {
	private const val RENDER_GLOBAL = "net/minecraft/client/renderer/RenderGlobal"
	private const val DISPATCHER = "net/minecraft/client/renderer/chunk/ChunkRenderDispatcher"
	private const val IN_CHUNK_DESC =
		"(Lnet/minecraft/util/BlockPos;Lnet/minecraft/client/renderer/chunk/RenderChunk;)Z"
	private const val UPDATE_NOW_DESC = "(Lnet/minecraft/client/renderer/chunk/RenderChunk;)Z"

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

	/** After `isPositionInRenderChunk` in setupTerrain; false sends the section to `chunksToUpdate`. */
	@JvmStatic
	fun rebuildNearbyNow(containsCamera: Boolean): Boolean = Minecraft189ChunkBuilding.rebuildNearbyNow(containsCamera)

	/** renderEntities HEAD. */
	@JvmStatic
	fun cullingBeforeEntities(viewer: Any, partialTicks: Float) =
		Minecraft189EntityCulling.beforeEntities(viewer as Entity, partialTicks)
}
