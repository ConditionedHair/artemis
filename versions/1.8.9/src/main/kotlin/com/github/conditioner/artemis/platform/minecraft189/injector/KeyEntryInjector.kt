package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiKeyBindingList\$KeyEntry")
internal object KeyEntryInjector : Injector() {
	private const val KEY_ENTRY = "net/minecraft/client/gui/GuiKeyBindingList\$KeyEntry"
	private const val KEY_BINDING = "Lnet/minecraft/client/settings/KeyBinding;"

	@Modify("drawEntry", "(IIIIIIIZ)V")
	fun patchDrawEntry(method: MethodNode) {
		if (hasCallback(method, "drawKeycap")) return
		val drawName = hookSymbols.method("net/minecraft/client/gui/GuiButton", "drawButton", DRAW_BUTTON_DESC)
		val drawDesc = hookSymbols.descriptor(DRAW_BUTTON_DESC)
		val draws =
			method.instructions.filterIsInstance<MethodInsnNode>().filter { it.name == drawName && it.desc == drawDesc }
		require(draws.size == 2) { "KeyEntry.drawEntry draws ${draws.size} buttons, expected reset and change" }
		val changeField = hookSymbols.field(KEY_ENTRY, "btnChangeKeyBinding")
		val lastButton =
			generateSequence(draws[1].previous) { it.previous }.filterIsInstance<FieldInsnNode>()
				.first { it.desc == "L${hookSymbols["net/minecraft/client/gui/GuiButton"]};" }
		require(lastButton.name == changeField) { "KeyEntry.drawEntry no longer draws the key button last" }
		method.instructions.insertBefore(
			draws[1],
			InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(
					FieldInsnNode(
						GETFIELD, hookSymbols[KEY_ENTRY], hookSymbols.field(KEY_ENTRY, "keybinding"),
						hookSymbols.descriptor(KEY_BINDING),
					),
				)
			},
		)
		method.instructions.set(
			draws[1], callback("drawKeycap", "(Ljava/lang/Object;Ljava/lang/Object;IILjava/lang/Object;)V"),
		)
	}

	@JvmStatic
	fun drawKeycap(button: Any, minecraft: Any, mouseX: Int, mouseY: Int, key: Any) =
		Minecraft189Controls.drawKeycap(button, minecraft, mouseX, mouseY, key)
}
