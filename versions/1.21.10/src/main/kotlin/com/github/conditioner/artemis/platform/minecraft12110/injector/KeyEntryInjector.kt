package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/options/controls/KeyBindsList\$KeyEntry")
internal object KeyEntryInjector : Injector() {
	private const val KEY_ENTRY = "net/minecraft/client/gui/screens/options/controls/KeyBindsList\$KeyEntry"
	private const val BUTTON = "net/minecraft/client/gui/components/Button"
	private const val ABSTRACT_WIDGET = "net/minecraft/client/gui/components/AbstractWidget"
	private const val ANY = "Ljava/lang/Object;"

	@Modify("renderContent", "(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V")
	fun patchRenderContent(method: MethodNode) {
		if (hasCallback(method, "drawKeycap")) return
		val draws = method.callsTo(hookSymbols, ABSTRACT_WIDGET, "render", RENDER_WIDGET_DESC, calledOn = BUTTON)
		check(draws.size == 2) { "KeyEntry.renderContent draws ${draws.size} buttons, expected reset and change" }
		val fields = method.instructions.toArray().filterIsInstance<FieldInsnNode>()
		val change = fields.last { method.instructions.indexOf(it) < method.instructions.indexOf(draws[1]) }
		check(change.name == hookSymbols.field(KEY_ENTRY, "changeButton")) { "KeyEntry.renderContent no longer draws the key button last" }
		val collision = fields.singleOrNull { it.name == hookSymbols.field(KEY_ENTRY, "hasCollision") && it.desc == "Z" }
		check(collision != null && (collision.next as? JumpInsnNode)?.opcode == IFEQ) {
			"KeyEntry.renderContent no longer checks hasCollision once before its bar"
		}
		method.instructions.insert(collision, callback("showCollisionBar", "(Z)Z"))
		method.instructions.insertBefore(draws[1], InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(
				FieldInsnNode(
					GETFIELD, hookSymbols[KEY_ENTRY], hookSymbols.field(KEY_ENTRY, "key"),
					hookSymbols.descriptor("Lnet/minecraft/client/KeyMapping;"),
				),
			)
			add(VarInsnNode(ALOAD, 0))
			add(collision.clone(emptyMap()))
		})
		method.instructions.set(draws[1], callback("drawKeycap", "($ANY${ANY}IIF${ANY}Z)V"))
	}

	@JvmStatic
	fun drawKeycap(
		button: Any,
		graphics: Any,
		mouseX: Int,
		mouseY: Int,
		partialTick: Float,
		key: Any,
		collides: Boolean,
	) = Minecraft12110Controls.drawKeycap(button, graphics, mouseX, mouseY, partialTick, key, collides)

	@JvmStatic
	fun showCollisionBar(collides: Boolean): Boolean = collides && !Minecraft12110Controls.styled()
}
