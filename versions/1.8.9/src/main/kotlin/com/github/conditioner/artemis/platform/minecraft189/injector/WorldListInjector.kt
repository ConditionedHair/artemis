package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiSelectWorld\$List")
internal object WorldListInjector : Injector() {
	@Modify("drawSlot", "(IIIIII)V")
	fun patchDrawSlot(method: MethodNode) {
		if (hasCallback(method, "drawRowText")) return
		val texts =
			method.callsTo(
				"net/minecraft/client/gui/Gui", "drawString",
				"(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V", expected = 3,
			)
		method.redirect(texts, callback("drawRowText", "(${ANY}${ANY}${ANY}III${ANY}I)V")) {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ILOAD, 1))
		}
	}

	private const val ANY = "Ljava/lang/Object;"

	@JvmStatic
	fun drawRowText(screen: Any, font: Any, text: Any, x: Int, y: Int, color: Int, list: Any, slot: Int) =
		Minecraft189Lists.drawRowText(screen, font, text, x, y, color, list, slot)
}
