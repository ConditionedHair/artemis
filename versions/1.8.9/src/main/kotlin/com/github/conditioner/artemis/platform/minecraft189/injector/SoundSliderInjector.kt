package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/GuiScreenOptionsSounds\$Button")
internal object SoundSliderInjector : Injector() {
	@Modify("mouseDragged", DRAW_BUTTON_DESC)
	fun patchMouseDragged(method: MethodNode) {
		if (hasCallback(method, "styled")) return
		method.skipSliderKnob("net/minecraft/client/gui/GuiScreenOptionsSounds\$Button", "field_146155_p", callback("styled", "()Z"))
	}

	@JvmStatic
	fun styled(): Boolean = Minecraft189Controls.styled()
}
