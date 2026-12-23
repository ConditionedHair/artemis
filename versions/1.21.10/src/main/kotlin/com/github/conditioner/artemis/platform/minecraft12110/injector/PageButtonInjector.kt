package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/inventory/PageButton")
internal object PageButtonInjector : Injector() {
	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "drawPage")) return
		method.drawFirst(callback("drawPage", "($ANY$ANY)Z"))
	}

	@JvmStatic
	fun drawPage(widget: Any, graphics: Any): Boolean = Minecraft12110Controls.drawPage(widget, graphics)
}
