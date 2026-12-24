package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/CommandSuggestions\$SuggestionsList")
internal object SuggestionsListInjector : Injector() {
	private const val RENDER_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;II)V"
	private const val TEXT_DESC = "(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"

	@Modify("render", RENDER_DESC)
	fun patchRender(method: MethodNode) {
		if (hasCallback(method, "drawText")) return
		method.redirect(
			method.callsTo(hookSymbols, GUI_GRAPHICS, "fill", "(IIIII)V", expected = 5), callback("fill", "(${ANY}IIIII)V"),
		)
		method.redirect(
			method.callsTo(hookSymbols, GUI_GRAPHICS, "drawString", TEXT_DESC, expected = 1),
			callback("drawText", "($ANY$ANY${ANY}III)V"),
		)
	}

	@JvmStatic
	@Inject("render", RENDER_DESC, At("HEAD"))
	fun drawPopup(popup: Any, graphics: Any) = Minecraft12110Lists.drawPopup(popup, graphics)

	@JvmStatic
	fun fill(graphics: Any, left: Int, top: Int, right: Int, bottom: Int, color: Int) =
		Minecraft12110Lists.fillPopup(graphics, left, top, right, bottom, color)

	@JvmStatic
	fun drawText(graphics: Any, font: Any, text: Any, x: Int, y: Int, color: Int) =
		Minecraft12110Lists.drawPopupText(graphics, font, text, x, y, color)
}
