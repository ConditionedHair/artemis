package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110TranslucentSorting
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("com/mojang/blaze3d/vertex/VertexSorting")
internal object VertexSortingInjector : Injector() {
	private const val SORT_OWNER = "it/unimi/dsi/fastutil/ints/IntArrays"
	private const val SORT_DESC = "([ILit/unimi/dsi/fastutil/ints/IntComparator;)V"
	private const val COMPARATOR_DESC = "([F)Lit/unimi/dsi/fastutil/ints/IntComparator;"
	private const val SORT_CALLBACK_DESC = "([ILjava/lang/Object;[F)V"

	@Modify(
		"lambda\$byDistance\$2",
		"(Lcom/mojang/blaze3d/vertex/VertexSorting\$DistanceFunction;Lcom/mojang/blaze3d/vertex/CompactVectorArray;)[I",
	)
	fun patchByDistance(method: MethodNode) {
		if (hasCallback(method, "translucentSortQuads")) return
		val sorts = method.instructions.filterIsInstance<MethodInsnNode>().filter {
			it.opcode == INVOKESTATIC && it.owner == SORT_OWNER && it.name == "mergeSort" && it.desc == SORT_DESC
		}
		require(sorts.size == 1) { "Expected one IntArrays.mergeSort call in VertexSorting.byDistance, found ${sorts.size}" }
		val sort = sorts.single()
		val build = sort.previous as? InvokeDynamicInsnNode
		require(build?.desc == COMPARATOR_DESC) { "VertexSorting.byDistance no longer builds its comparator from the key array" }
		val keys = build.previous as? VarInsnNode
		require(keys?.opcode == ALOAD) { "VertexSorting.byDistance no longer passes a local key array" }
		method.instructions.insertBefore(sort, VarInsnNode(ALOAD, keys.`var`))
		method.instructions.set(sort, callback("translucentSortQuads", SORT_CALLBACK_DESC))
	}

	@JvmStatic
	fun translucentSortQuads(order: IntArray, comparator: Any, keys: FloatArray) =
		Minecraft12110TranslucentSorting.sort(order, comparator, keys)
}
