package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/components/AbstractSliderButton")
internal object AbstractSliderButtonInjector : Injector() {
	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "drawSlider")) return
		method.drawFirst(callback("drawSlider", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
	}

	@JvmStatic
	fun drawSlider(widget: Any, graphics: Any): Boolean = Minecraft12110Controls.drawSlider(widget, graphics)
}
