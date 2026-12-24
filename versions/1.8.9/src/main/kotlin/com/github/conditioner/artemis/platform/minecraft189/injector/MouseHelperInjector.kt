package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input
import net.minecraft.util.MouseHelper

@Hook("net/minecraft/util/MouseHelper")
internal object MouseHelperInjector : Injector() {
	@JvmStatic
	@Inject("mouseXYChange", "()V", At("RETURN"))
	fun captureMotion(helper: Any) {
		val mouse = helper as MouseHelper
		Minecraft189Input.recordMotion(mouse.deltaX.toDouble(), -mouse.deltaY.toDouble())
	}
}
