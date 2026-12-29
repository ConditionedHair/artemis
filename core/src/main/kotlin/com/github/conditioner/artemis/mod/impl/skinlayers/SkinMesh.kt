package com.github.conditioner.artemis.mod.impl.skinlayers

class SkinMesh internal constructor(
	val vertices: FloatArray,
	val directions: Array<SkinDirection>,
	val faceCount: Int,
) {
	val quadCount: Int
		get() = directions.size

	val isEmpty: Boolean
		get() = directions.isEmpty()

	companion object {
		const val VERTEX_SIZE = 5
		const val QUAD_SIZE = 4 * VERTEX_SIZE

		fun build(mask: SkinMask, box: SkinBox): SkinMesh = SkinMeshBuilder(mask, box).build()
	}
}
