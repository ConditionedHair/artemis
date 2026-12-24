package com.github.conditioner.artemis.mod.impl.optimizations.culling

import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod

object EntityCulling {
	private var active = false

	var open: CullingSnapshot? = null
		private set

	var labelsStayVisible = false
		private set

	val blockEntitiesActive: Boolean
		get() = active && OptimizationsMod.instance?.blockEntityCullingActive == true

	fun begin(allowed: Boolean, snapshot: (distance: Int) -> CullingSnapshot) {
		open = null
		val mod = OptimizationsMod.instance?.takeIf { allowed && it.entityCullingActive }
		active = mod != null
		if (mod == null) return CullingEngine.clear()
		if (!CullingEngine.wantsSnapshot()) return
		labelsStayVisible = mod.nametagsThroughWalls.value && NametagsMod.currentStyle()?.hideAll != true
		open = snapshot(mod.cullingDistanceBlocks)
	}

	fun submit() {
		val snapshot = open ?: return
		open = null
		CullingEngine.submit(snapshot)
	}

	fun entityVisible(vanilla: Boolean, entity: Any): Boolean =
		vanilla &&
			(!active || OptimizationsMod.instance?.entityCullingActive != true || !CullingEngine.isCulled(entity))

	fun blockEntityHidden(blockEntity: Any): Boolean = blockEntitiesActive && CullingEngine.isCulled(blockEntity)
}
