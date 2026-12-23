package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/GuiLockIconButton")
internal object GuiLockIconButtonInjector : Injector() {
	@Modify("drawButton", DRAW_BUTTON_DESC)
	fun patchDrawButton(method: MethodNode) {
		if (hasCallback(method, "drawIcon")) return
		method.drawIconFirst(callback("drawIcon", "(Ljava/lang/Object;II)Z"))
	}

	@JvmStatic
	fun drawIcon(button: Any, mouseX: Int, mouseY: Int): Boolean = Minecraft189Controls.drawIcon(button, mouseX, mouseY)
}
