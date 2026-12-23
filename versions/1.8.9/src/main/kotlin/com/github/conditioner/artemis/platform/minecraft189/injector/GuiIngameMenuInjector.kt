package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import com.github.conditioner.artemis.ui.screen.ModulesButton
import net.minecraft.client.gui.GuiButton
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiIngameMenu")
internal object GuiIngameMenuInjector : Injector() {
	private const val GUI_SCREEN = "net/minecraft/client/gui/GuiScreen"
	private const val WIDTH = 200
	private const val HEIGHT = 20
	private const val ROW = 56

	@Modify("initGui", "()V")
	fun patchInitGui(method: MethodNode) {
		if (hasCallback(method, "addModulesButton")) return
		val end = method.instructions.filter { it.opcode == RETURN }
		require(end.size == 1) { "GuiIngameMenu.initGui returns ${end.size} times, expected once" }
		method.instructions.insertBefore(
			end.single(),
			InsnList().apply {
				listOf("buttonList" to "Ljava/util/List;", "width" to "I", "height" to "I").forEach { (name, desc) ->
					add(VarInsnNode(ALOAD, 0))
					add(FieldInsnNode(GETFIELD, hookSymbols[GUI_SCREEN], hookSymbols.field(GUI_SCREEN, name), desc))
				}
				add(callback("addModulesButton", "(Ljava/lang/Object;II)V"))
			},
		)
	}

	@Modify("actionPerformed", "(Lnet/minecraft/client/gui/GuiButton;)V")
	fun patchActionPerformed(method: MethodNode) {
		if (hasCallback(method, "openModules")) return
		method.requireInstructionFirst("GuiIngameMenu.actionPerformed")
		method.instructions.insert(
			returnIf {
				add(VarInsnNode(ALOAD, 1))
				add(callback("openModules", "(Ljava/lang/Object;)Z"))
			},
		)
	}

	@JvmStatic
	fun addModulesButton(buttons: Any, width: Int, height: Int) {
		@Suppress("UNCHECKED_CAST")
		(buttons as MutableList<GuiButton>).add(
			GuiButton(
				Minecraft189Controls.MODULES_BUTTON, (width - WIDTH) / 2, height / 4 + ROW, WIDTH, HEIGHT, ModulesButton.LABEL,
			),
		)
	}

	@JvmStatic
	fun openModules(button: Any): Boolean {
		if ((button as GuiButton).id != Minecraft189Controls.MODULES_BUTTON) return false
		ModulesButton.open()
		return true
	}
}
