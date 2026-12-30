package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeShape

interface CapeShapeHolder {
	fun `artemis$capeShape`(): CapeShape?

	fun `artemis$holdCapeShape`(shape: CapeShape?)
}
