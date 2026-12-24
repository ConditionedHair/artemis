package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiScreen")
internal object GuiScreenInjector : Injector() {
	@Modify("handleInput", "()V")
	fun patchHandleInput(method: MethodNode) {
		method.redirectInputPolling()
	}

	@JvmStatic
	@Inject("drawHoveringText", "(Ljava/util/List;II)V", At("HEAD"), Effect.SKIP)
	fun drawTooltip(screen: Any, lines: Any, mouseX: Int, mouseY: Int): Boolean =
		Minecraft189Lists.drawTooltip(screen, lines, mouseX, mouseY)
}
