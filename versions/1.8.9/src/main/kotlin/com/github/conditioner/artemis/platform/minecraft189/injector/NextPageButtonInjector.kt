package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiScreenBook\$NextPageButton")
internal object NextPageButtonInjector : Injector() {
	@Modify("drawButton", DRAW_BUTTON_DESC)
	fun patchDrawButton(method: MethodNode) {
		if (hasCallback(method, "drawPage")) return
		method.drawIconFirst(callback("drawPage", "(Ljava/lang/Object;II)Z"))
	}

	@JvmStatic
	fun drawPage(button: Any, mouseX: Int, mouseY: Int): Boolean = Minecraft189Controls.drawPage(button, mouseX, mouseY)
}
