package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RegionRenderer
import net.minecraft.client.renderer.ChunkRenderContainer
import net.minecraft.client.renderer.RenderGlobal
import net.minecraft.client.renderer.chunk.RenderChunk
import net.minecraft.util.EnumWorldBlockLayer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * The region terrain renderer's seams in `RenderGlobal` (`docs/RENDERER.md`, section 5): the mode
 * latch in `loadRenderers` and before `setupTerrain`, and the layer walk and draw in
 * `renderBlockLayer`. Kept apart from [RenderGlobalInjector]; both hook the same class.
 */
@Hook("net/minecraft/client/renderer/RenderGlobal")
internal object RenderGlobalTerrainInjector : Injector() {
	private const val RENDER_GLOBAL = "net/minecraft/client/renderer/RenderGlobal"
	private const val CONTAINER = "net/minecraft/client/renderer/ChunkRenderContainer"
	private const val ADD_DESC = "(Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/util/EnumWorldBlockLayer;)V"
	private const val LAYER_DESC = "(Lnet/minecraft/util/EnumWorldBlockLayer;)V"
	private const val CONTAINER_DESC = "Lnet/minecraft/client/renderer/ChunkRenderContainer;"
	private const val INITIALIZE_DESC = "(DDD)V"

	/** Latch the mode for the frustum being built, and empty every region. */
	@Modify(name = "loadRenderers", desc = "()V")
	fun loadRenderers(method: MethodNode) {
		if (hasCallback(method, "beforeLoadRenderers")) return
		method.instructions.insert(callback("beforeLoadRenderers", "()V"))
	}

	/**
	 * Reload once the gate leaves the latched mode, before this frame's terrain is set up. Also
	 * routes `renderContainer.initialize(x, y, z)` through a callback (same stack effect) that
	 * records the camera position vanilla gives the container, so region origins are relative to
	 * exactly the position vanilla's per-section translate would use.
	 */
	@Modify(
		name = "setupTerrain",
		desc = "(Lnet/minecraft/entity/Entity;DLnet/minecraft/client/renderer/culling/ICamera;IZ)V",
	)
	fun setupTerrain(method: MethodNode) {
		if (!hasCallback(method, "beforeSetupTerrain")) {
			method.instructions.insert(InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("beforeSetupTerrain", "(Ljava/lang/Object;)V"))
			})
		}
		if (!hasCallback(method, "initializeContainer")) {
			val container = hookSymbols[CONTAINER]
			val initialize = hookSymbols.method(CONTAINER, "initialize", INITIALIZE_DESC)
			val calls = method.instructions.filter {
				it is MethodInsnNode && it.opcode == INVOKEVIRTUAL && it.owner == container && it.name == initialize &&
					it.desc == INITIALIZE_DESC
			}
			require(calls.size == 1) {
				"Expected one ChunkRenderContainer.initialize call in RenderGlobal.setupTerrain, found ${calls.size}"
			}
			method.instructions.set(calls.single(), callback("initializeContainer", "(Ljava/lang/Object;DDD)V"))
		}
	}

	/**
	 * `renderBlockLayer(layer, partialTicks, pass, entity)` walks `renderInfos` (backwards for
	 * TRANSLUCENT), adds each section with a non-empty layer to `renderContainer`, then calls the
	 * private `renderBlockLayer(layer)` to draw them. The add becomes a callback with the same stack
	 * effect, and the private draw is skipped when the callback before it drew the region list. The
	 * walk, its empty-layer filter, translucent resorting, profiler sections and the returned count
	 * are untouched.
	 */
	@Modify(
		name = "renderBlockLayer",
		desc = "(Lnet/minecraft/util/EnumWorldBlockLayer;DILnet/minecraft/entity/Entity;)I",
	)
	fun renderBlockLayer(method: MethodNode) {
		if (hasCallback(method, "addRenderChunk")) return
		val renderGlobal = hookSymbols[RENDER_GLOBAL]
		val container = hookSymbols[CONTAINER]
		val insns = method.instructions.toArray().asList()

		val addName = hookSymbols.method(CONTAINER, "addRenderChunk", ADD_DESC)
		val adds = insns.filter {
			it is MethodInsnNode && it.opcode == INVOKEVIRTUAL && it.owner == container && it.name == addName &&
				it.desc == hookSymbols.descriptor(ADD_DESC)
		}
		require(adds.size == 1) { "Expected one addRenderChunk call in RenderGlobal.renderBlockLayer, found ${adds.size}" }

		val drawName = hookSymbols.method(RENDER_GLOBAL, "renderBlockLayer", LAYER_DESC)
		val draws = insns.filter {
			it is MethodInsnNode && it.opcode == INVOKESPECIAL && it.owner == renderGlobal && it.name == drawName &&
				it.desc == hookSymbols.descriptor(LAYER_DESC)
		}
		require(draws.size == 1) { "Expected one private renderBlockLayer call in renderBlockLayer, found ${draws.size}" }
		val draw = draws.single()
		val layerLoad = draw.previousReal()
		val thisLoad = layerLoad?.previousReal()
		require(layerLoad is VarInsnNode && layerLoad.opcode == ALOAD && layerLoad.`var` == 1 &&
			thisLoad is VarInsnNode && thisLoad.opcode == ALOAD && thisLoad.`var` == 0) {
			"renderBlockLayer no longer draws with this.renderBlockLayer(layer)"
		}
		require(insns.indexOf(adds.single()) < insns.indexOf(thisLoad)) {
			"renderBlockLayer no longer adds its sections before drawing them"
		}
		// The skip target gets an F_SAME frame: valid only if no local changes type between the
		// previous frame and the draw, so locals there are exactly the previous frame's.
		val previousFrame = generateSequence(thisLoad.previous) { it.previous }.firstOrNull { it is FrameNode }
		require(previousFrame != null) { "renderBlockLayer has no stack map frame before its draw" }
		val between = generateSequence(previousFrame.next) { it.next }.takeWhile { it !== draw }.toList()
		require(between.none { it is VarInsnNode && it.opcode in ISTORE..ASTORE }) {
			"renderBlockLayer stores a local between its last frame and its draw"
		}
		require(method.tryCatchBlocks.none { block ->
			insns.indexOf(block.start) <= insns.indexOf(draw) && insns.indexOf(draw) < insns.indexOf(block.end)
		}) { "renderBlockLayer's draw is inside a try block" }

		val skip = LabelNode()
		val containerField = hookSymbols.field(RENDER_GLOBAL, "renderContainer")
		method.instructions.insertBefore(thisLoad, InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, renderGlobal, containerField, hookSymbols.descriptor(CONTAINER_DESC)))
			add(VarInsnNode(ALOAD, 1))
			add(callback("drawRegionLayer", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
			add(JumpInsnNode(IFNE, skip))
		})
		method.instructions.insert(draw, InsnList().apply {
			add(skip)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
		// Same stack effect: container, section and layer in; nothing out.
		method.instructions.set(
			adds.single(),
			callback("addRenderChunk", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"),
		)
	}

	private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
		generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }

	/** loadRenderers HEAD, even when there is no world. */
	@JvmStatic
	fun beforeLoadRenderers() = Minecraft189RegionRenderer.beforeLoadRenderers()

	/** setupTerrain HEAD. */
	@JvmStatic
	fun beforeSetupTerrain(renderGlobal: Any) = Minecraft189RegionRenderer.beforeSetupTerrain(renderGlobal as RenderGlobal)

	/** Replaces `renderContainer.initialize(x, y, z)` in setupTerrain. */
	@JvmStatic
	fun initializeContainer(container: Any, x: Double, y: Double, z: Double) =
		Minecraft189RegionRenderer.initializeContainer(container as ChunkRenderContainer, x, y, z)

	/** Replaces `renderContainer.addRenderChunk(section, layer)`. */
	@JvmStatic
	fun addRenderChunk(container: Any, chunk: Any, layer: Any) =
		Minecraft189RegionRenderer.addRenderChunk(container as ChunkRenderContainer, chunk as RenderChunk, layer as EnumWorldBlockLayer)

	/** Before the private `renderBlockLayer(layer)`; true skips it. */
	@JvmStatic
	fun drawRegionLayer(container: Any, layer: Any): Boolean =
		Minecraft189RegionRenderer.drawLayer(container as ChunkRenderContainer, layer as EnumWorldBlockLayer)
}
