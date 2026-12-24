package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/CommandSuggestions")
internal object CommandSuggestionsInjector : Injector() {
	@Modify("renderUsage", "(Lnet/minecraft/client/gui/GuiGraphics;)V")
	fun patchRenderUsage(method: MethodNode) {
		if (hasCallback(method, "fill")) return
		method.redirect(
			method.callsTo(hookSymbols, GUI_GRAPHICS, "fill", "(IIIII)V", expected = 1), callback("fill", "(${ANY}IIIII)V"),
		)
	}

	@JvmStatic
	fun fill(graphics: Any, left: Int, top: Int, right: Int, bottom: Int, color: Int) =
		Minecraft12110Lists.fillUsage(graphics, left, top, right, bottom, color)
}
