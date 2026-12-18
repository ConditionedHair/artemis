package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ChunkBuilding
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RegionRenderer
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.chunk.CompiledChunk
import net.minecraft.client.renderer.chunk.RenderChunk
import net.minecraft.util.EnumWorldBlockLayer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher")
internal object ChunkRenderDispatcherInjector : Injector() {
	private const val DISPATCHER = "net/minecraft/client/renderer/chunk/ChunkRenderDispatcher"
	private const val WORKER = "net/minecraft/client/renderer/chunk/ChunkRenderWorker"
	private const val QUEUES = "com/google/common/collect/Queues"
	private const val COUNT_DESC = "(Ljava/lang/Object;)I"
	private const val MINECRAFT = "net/minecraft/client/Minecraft"
	private const val WORLD_RENDERER = "net/minecraft/client/renderer/WorldRenderer"
	private const val UPLOAD_DESC =
		"(Lnet/minecraft/util/EnumWorldBlockLayer;Lnet/minecraft/client/renderer/WorldRenderer;" +
			"Lnet/minecraft/client/renderer/chunk/RenderChunk;Lnet/minecraft/client/renderer/chunk/CompiledChunk;)" +
			"Lcom/google/common/util/concurrent/ListenableFuture;"
	private const val VERTEX_BUFFER_DESC =
		"(Lnet/minecraft/client/renderer/WorldRenderer;Lnet/minecraft/client/renderer/vertex/VertexBuffer;)V"
	private const val DISPLAY_LIST_DESC =
		"(Lnet/minecraft/client/renderer/WorldRenderer;ILnet/minecraft/client/renderer/chunk/RenderChunk;)V"

	@Modify(name = "<init>", desc = "()V")
	fun init(method: MethodNode) {
		if (hasCallback(method, "chunkBuilderThreads")) return
		val buffersField = hookSymbols.field(DISPATCHER, "queueFreeRenderBuilders")
		val owner = hookSymbols[DISPATCHER]
		val worker = hookSymbols[WORKER]
		val insns = method.instructions.toArray().asList()

		val capacity = insns.filter {
			it.opcode == ICONST_5 &&
				it.nextReal().let { call -> call is MethodInsnNode && call.owner == QUEUES && call.name == "newArrayBlockingQueue" } &&
				it.nextReal()?.nextReal().let { put -> put is FieldInsnNode && put.opcode == PUTFIELD && put.owner == owner && put.name == buffersField }
		}
		val threads = insns.filter {
			it.opcode == ICONST_2 &&
				it.nextReal()?.opcode == IF_ICMPGE &&
				it.nextReal()?.nextReal().let { new -> new is TypeInsnNode && new.opcode == NEW && new.desc == worker }
		}
		val buffers = insns.filter {
			it.opcode == ICONST_5 &&
				it.nextReal()?.opcode == IF_ICMPGE &&
				it.nextReal()?.nextReal()?.opcode == ALOAD &&
				it.nextReal()?.nextReal()?.nextReal().let { get -> get is FieldInsnNode && get.opcode == GETFIELD && get.name == buffersField }
		}
		require(capacity.size == 1 && threads.size == 1 && buffers.size == 1) {
			"Unexpected ChunkRenderDispatcher.<init>: ${capacity.size} buffer queues, ${threads.size} worker loops, ${buffers.size} buffer loops"
		}
		require(insns.indexOf(capacity.single()) < insns.indexOf(threads.single()) &&
			insns.indexOf(threads.single()) < insns.indexOf(buffers.single())) {
			"ChunkRenderDispatcher.<init> no longer creates the buffer queue, then workers, then buffers"
		}
		replaceWithCount(method, capacity.single(), "chunkBuilderBuffers")
		replaceWithCount(method, threads.single(), "chunkBuilderThreads")
		replaceWithCount(method, buffers.single(), "chunkBuilderBuffers")
	}

	@Modify(name = "stopChunkUpdates", desc = "()V")
	fun stopChunkUpdates(method: MethodNode) {
		if (hasCallback(method, "chunkBuilderBuffers")) return
		val counts = method.instructions.toArray().filter {
			it.opcode == ICONST_5 &&
				it.previousReal().let { size -> size is MethodInsnNode && size.owner == "java/util/List" && size.name == "size" } &&
				it.nextReal()?.opcode == IF_ICMPEQ
		}
		require(counts.size == 1) {
			"Expected one `list.size() == 5` test in ChunkRenderDispatcher.stopChunkUpdates, found ${counts.size}"
		}
		replaceWithCount(method, counts.single(), "chunkBuilderBuffers")
	}

	@Modify(name = "uploadChunk", desc = UPLOAD_DESC)
	fun uploadChunk(method: MethodNode) {
		if (hasCallback(method, "uploadToRegions")) return
		val owner = hookSymbols[DISPATCHER]
		val insns = method.instructions.toArray().asList()
		fun index(insn: AbstractInsnNode) = insns.indexOf(insn)
		fun calls(className: String, name: String, desc: String) = insns.filter {
			it is MethodInsnNode && it.owner == hookSymbols[className] &&
				it.name == hookSymbols.method(className, name, desc) && it.desc == hookSymbols.descriptor(desc)
		}

		val threadTests = calls(MINECRAFT, "isCallingFromMinecraftThread", "()Z")
		require(threadTests.size == 1) { "Expected one isCallingFromMinecraftThread test in uploadChunk, found ${threadTests.size}" }
		val branch = threadTests.single().nextReal()
		require(branch is JumpInsnNode && branch.opcode == IFEQ) { "uploadChunk no longer branches on the render thread" }

		val vertexBuffer = calls(DISPATCHER, "uploadVertexBuffer", VERTEX_BUFFER_DESC)
		val displayList = calls(DISPATCHER, "uploadDisplayList", DISPLAY_LIST_DESC)
		val translations = calls(WORLD_RENDERER, "setTranslation", "(DDD)V")
		require(vertexBuffer.size == 1 && displayList.size == 1 && translations.size == 1) {
			"Unexpected uploadChunk: ${vertexBuffer.size} vertex buffer uploads, ${displayList.size} display list " +
				"uploads, ${translations.size} setTranslation calls"
		}
		require(vertexBuffer.single().let { it is MethodInsnNode && it.opcode == INVOKESPECIAL && it.owner == owner } &&
			displayList.single().let { it is MethodInsnNode && it.opcode == INVOKESPECIAL && it.owner == owner }) {
			"uploadChunk no longer calls its own private uploads"
		}
		val translation = translations.single()
		val zeros = generateSequence(translation.previousReal()) { it.previousReal() }.take(3).toList()
		val rendererLoad = zeros.lastOrNull()?.previousReal()
		require(zeros.size == 3 && zeros.all { it.opcode == DCONST_0 } &&
			rendererLoad is VarInsnNode && rendererLoad.opcode == ALOAD && rendererLoad.`var` == 2) {
			"uploadChunk no longer resets worldRenderer's translation to zero"
		}
		val lead = generateSequence(rendererLoad.previous) { it.previous }.takeWhile { it.opcode < 0 }.toList()
		val join = lead.filterIsInstance<LabelNode>().firstOrNull { label ->
			insns.any { it is JumpInsnNode && it.opcode == GOTO && it.label === label }
		}
		require(join != null && lead.any { it is FrameNode }) {
			"uploadChunk's uploads no longer join before setTranslation"
		}
		val start = index(branch)
		val end = index(rendererLoad)
		require(index(vertexBuffer.single()) in start..end && index(displayList.single()) in start..end && end < index(branch.label)) {
			"uploadChunk's render-thread uploads moved outside the render-thread branch"
		}
		require(insns.subList(start, end).none { it is VarInsnNode && it.opcode in ISTORE..ASTORE }) {
			"uploadChunk stores a local before its uploads join"
		}
		require(insns.subList(end, index(branch.label)).filter { it.opcode >= 0 }.map { it.opcode }.takeLast(2) ==
			listOf(INVOKESTATIC, ARETURN)) { "uploadChunk's render-thread branch no longer returns an immediate future" }

		method.instructions.insert(branch, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ALOAD, 3))
			add(VarInsnNode(ALOAD, 4))
			add(callback("uploadToRegions", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Z"))
			add(JumpInsnNode(IFNE, join))
		})
	}

	private fun replaceWithCount(method: MethodNode, constant: AbstractInsnNode, callback: String) {
		method.instructions.insertBefore(constant, VarInsnNode(ALOAD, 0))
		method.instructions.set(constant, callback(callback, COUNT_DESC))
	}

	private fun AbstractInsnNode.nextReal(): AbstractInsnNode? =
		generateSequence(next) { it.next }.firstOrNull { it.opcode >= 0 }

	private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
		generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }

	@JvmStatic
	fun chunkBuilderThreads(dispatcher: Any): Int = Minecraft189ChunkBuilding.threads(dispatcher)

	@JvmStatic
	fun uploadToRegions(layer: Any, renderer: Any, chunk: Any, compiled: Any): Boolean =
		Minecraft189RegionRenderer.upload(
			layer as EnumWorldBlockLayer,
			renderer as WorldRenderer,
			chunk as RenderChunk,
			compiled as CompiledChunk,
		)

	@JvmStatic
	fun chunkBuilderBuffers(dispatcher: Any): Int = Minecraft189ChunkBuilding.buffers(dispatcher)
}
