package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/CommandSuggestions\$SuggestionsList")
internal object SuggestionsListInjector : Injector() {
	private const val TEXT_DESC = "(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"

	@Modify("render", "(Lnet/minecraft/client/gui/GuiGraphics;II)V")
	fun patchRender(method: MethodNode) {
		if (hasCallback(method, "drawPopup")) return
		method.redirect(
			method.callsTo(GUI_GRAPHICS, "fill", "(IIIII)V", expected = 5), callback("fill", "(${ANY}IIIII)V"),
		)
		method.redirect(
			method.callsTo(GUI_GRAPHICS, "drawString", TEXT_DESC, expected = 1),
			callback("drawText", "($ANY$ANY${ANY}III)V"),
		)
		method.instructions.insert(
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(VarInsnNode(ALOAD, 1))
				add(callback("drawPopup", "($ANY$ANY)V"))
			},
		)
	}

	@JvmStatic
	fun drawPopup(popup: Any, graphics: Any) = Minecraft12110Lists.drawPopup(popup, graphics)

	@JvmStatic
	fun fill(graphics: Any, left: Int, top: Int, right: Int, bottom: Int, color: Int) =
		Minecraft12110Lists.fillPopup(graphics, left, top, right, bottom, color)

	@JvmStatic
	fun drawText(graphics: Any, font: Any, text: Any, x: Int, y: Int, color: Int) =
		Minecraft12110Lists.drawPopupText(graphics, font, text, x, y, color)
}
