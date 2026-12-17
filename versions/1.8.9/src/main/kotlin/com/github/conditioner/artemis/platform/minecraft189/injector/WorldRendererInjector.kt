package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189TranslucentSorting
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Fast translucent sorting: `sortVertexData` computes each quad's squared distance into a
 * `float[]`, sorts a boxed `Integer[]` of quad indices with an anonymous comparator over that
 * array, then permutes the quads. Only the `Arrays.sort` call changes: it becomes a callback that
 * is also handed the distance array, so vanilla's keys and its permutation loop are kept.
 */
@Hook("net/minecraft/client/renderer/WorldRenderer")
internal object WorldRendererInjector : Injector() {
	private const val SORT_OWNER = "java/util/Arrays"
	private const val SORT_DESC = "([Ljava/lang/Object;Ljava/util/Comparator;)V"
	private const val SORT_CALLBACK_DESC = "([Ljava/lang/Object;Ljava/util/Comparator;[F)V"

	@Modify(name = "sortVertexData", desc = "(FFF)V")
	fun sortVertexData(method: MethodNode) {
		if (hasCallback(method, "translucentSortQuads")) return
		val sorts = method.instructions.filterIsInstance<MethodInsnNode>().filter {
			it.opcode == INVOKESTATIC && it.owner == SORT_OWNER && it.name == "sort" && it.desc == SORT_DESC
		}
		require(sorts.size == 1) { "Expected one Arrays.sort call in WorldRenderer.sortVertexData, found ${sorts.size}" }
		val sort = sorts.single()
		// The comparator is built in place: new WorldRenderer$1(this, distances).
		val build = sort.previous as? MethodInsnNode
		require(build?.opcode == INVOKESPECIAL && build.name == "<init>" && build.desc.endsWith("[F)V")) {
			"WorldRenderer.sortVertexData no longer builds its comparator from the distance array"
		}
		val distances = build.previous as? VarInsnNode
		require(distances?.opcode == ALOAD) { "WorldRenderer.sortVertexData no longer passes a local distance array" }
		method.instructions.insertBefore(sort, VarInsnNode(ALOAD, distances.`var`))
		method.instructions.set(sort, callback("translucentSortQuads", SORT_CALLBACK_DESC))
	}

	/** In place of `Arrays.sort(order, comparator)`; [distances] holds each quad's sort key. */
	@JvmStatic
	fun translucentSortQuads(order: Array<Any?>, comparator: Comparator<Any?>, distances: FloatArray) =
		Minecraft189TranslucentSorting.sort(order, comparator, distances)
}
