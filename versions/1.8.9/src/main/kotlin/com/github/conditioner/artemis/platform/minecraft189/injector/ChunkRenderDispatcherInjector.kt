package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ChunkBuilding
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Builder threads: vanilla's dispatcher starts two section compile workers and keeps five region
 * buffers in a queue of capacity five. Each hard-coded count becomes a callback that takes the
 * dispatcher, so the buffer queue, its fill loop and `stopChunkUpdates` all agree on one count.
 */
@Hook("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher")
internal object ChunkRenderDispatcherInjector : Injector() {
	private const val DISPATCHER = "net/minecraft/client/renderer/chunk/ChunkRenderDispatcher"
	private const val WORKER = "net/minecraft/client/renderer/chunk/ChunkRenderWorker"
	private const val QUEUES = "com/google/common/collect/Queues"
	private const val COUNT_DESC = "(Ljava/lang/Object;)I"

	@Modify(name = "<init>", desc = "()V")
	fun init(method: MethodNode) {
		if (hasCallback(method, "chunkBuilderThreads")) return
		val buffersField = hookSymbols.field(DISPATCHER, "queueFreeRenderBuilders")
		val owner = hookSymbols[DISPATCHER]
		val worker = hookSymbols[WORKER]
		val insns = method.instructions.toArray().asList()

		// Queues.newArrayBlockingQueue(5) stored into queueFreeRenderBuilders; the other is the task queue.
		val capacity = insns.filter {
			it.opcode == ICONST_5 &&
				it.nextReal().let { call -> call is MethodInsnNode && call.owner == QUEUES && call.name == "newArrayBlockingQueue" } &&
				it.nextReal()?.nextReal().let { put -> put is FieldInsnNode && put.opcode == PUTFIELD && put.owner == owner && put.name == buffersField }
		}
		// for (i = 0; i < 2; ++i) { new ChunkRenderWorker(this) ... }
		val threads = insns.filter {
			it.opcode == ICONST_2 &&
				it.nextReal()?.opcode == IF_ICMPGE &&
				it.nextReal()?.nextReal().let { new -> new is TypeInsnNode && new.opcode == NEW && new.desc == worker }
		}
		// for (i = 0; i < 5; ++i) { queueFreeRenderBuilders.add(new RegionRenderCacheBuilder()) }
		val buffers = insns.filter {
			it.opcode == ICONST_5 &&
				it.nextReal()?.opcode == IF_ICMPGE &&
				it.nextReal()?.nextReal()?.opcode == ALOAD &&
				it.nextReal()?.nextReal()?.nextReal().let { get -> get is FieldInsnNode && get.opcode == GETFIELD && get.name == buffersField }
		}
		require(capacity.size == 1 && threads.size == 1 && buffers.size == 1) {
			"Unexpected ChunkRenderDispatcher.<init>: ${capacity.size} buffer queues, ${threads.size} worker loops, ${buffers.size} buffer loops"
		}
		// The queue must exist before the buffer loop fills it, and the workers start before it is filled.
		require(insns.indexOf(capacity.single()) < insns.indexOf(threads.single()) &&
			insns.indexOf(threads.single()) < insns.indexOf(buffers.single())) {
			"ChunkRenderDispatcher.<init> no longer creates the buffer queue, then workers, then buffers"
		}
		replaceWithCount(method, capacity.single(), "chunkBuilderBuffers")
		replaceWithCount(method, threads.single(), "chunkBuilderThreads")
		replaceWithCount(method, buffers.single(), "chunkBuilderBuffers")
	}

	/** Takes back every buffer before returning them; it must wait for as many as the dispatcher holds. */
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

	/** Same stack effect as the constant it replaces: push `this`, call, leave one int. */
	private fun replaceWithCount(method: MethodNode, constant: AbstractInsnNode, callback: String) {
		method.instructions.insertBefore(constant, VarInsnNode(ALOAD, 0))
		method.instructions.set(constant, callback(callback, COUNT_DESC))
	}

	private fun AbstractInsnNode.nextReal(): AbstractInsnNode? =
		generateSequence(next) { it.next }.firstOrNull { it.opcode >= 0 }

	private fun AbstractInsnNode.previousReal(): AbstractInsnNode? =
		generateSequence(previous) { it.previous }.firstOrNull { it.opcode >= 0 }

	/** Worker threads for this dispatcher, fixed when it is built. */
	@JvmStatic
	fun chunkBuilderThreads(dispatcher: Any): Int = Minecraft189ChunkBuilding.threads(dispatcher)

	/** Region buffers (and the free-buffer queue capacity) for this dispatcher. */
	@JvmStatic
	fun chunkBuilderBuffers(dispatcher: Any): Int = Minecraft189ChunkBuilding.buffers(dispatcher)
}
