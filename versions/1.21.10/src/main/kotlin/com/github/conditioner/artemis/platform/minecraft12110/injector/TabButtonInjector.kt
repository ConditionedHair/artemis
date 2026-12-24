package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/TabButton")
internal object TabButtonInjector : Injector() {
	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "drawTab")) return
		method.drawFirst(callback("drawTab", "($ANY$ANY)Z"))
	}

	@JvmStatic
	fun drawTab(widget: Any, graphics: Any): Boolean = Minecraft12110Controls.drawTab(widget, graphics)
}
