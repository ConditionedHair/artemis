package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.returnIf
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/SpriteIconButton\$CenteredIcon")
internal object CenteredIconInjector : Injector() {
	private const val ABSTRACT_BUTTON = "net/minecraft/client/gui/components/AbstractButton"
	private const val ICON_BUTTON = "net/minecraft/client/gui/components/SpriteIconButton"

	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "replacesIcon")) return
		val background = method.callsTo(hookSymbols, ABSTRACT_BUTTON, "renderWidget", RENDER_WIDGET_DESC, calledOn = ICON_BUTTON)
			.filter { it.opcode == INVOKESPECIAL }
		check(background.size == 1) { "CenteredIcon.renderWidget draws ${background.size} backgrounds, expected one" }
		method.instructions.insert(
			background.single(),
			returnIf {
				add(VarInsnNode(ALOAD, 0))
				add(callback("replacesIcon", "(Ljava/lang/Object;)Z"))
			},
		)
	}

	@JvmStatic
	fun replacesIcon(widget: Any): Boolean = Minecraft12110Controls.replacesIcon(widget)
}
