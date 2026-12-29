package com.github.conditioner.artemis.mod.impl.skinlayers

class SkinMeshes(private val mask: SkinMask) {
	private val meshes = arrayOfNulls<SkinMesh>(SkinBox.entries.size)

	operator fun get(box: SkinBox): SkinMesh =
		meshes[box.ordinal] ?: SkinMesh.build(mask, box).also { meshes[box.ordinal] = it }
}
