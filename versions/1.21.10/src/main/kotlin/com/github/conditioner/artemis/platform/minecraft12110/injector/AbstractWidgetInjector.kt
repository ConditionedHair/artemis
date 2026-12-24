package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Widgets
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/AbstractWidget")
internal object AbstractWidgetInjector : Injector() {
	private const val WIDGET = "net/minecraft/client/gui/components/AbstractWidget"
	private val arguments = listOf(ALOAD to 0, ALOAD to 1, ILOAD to 2, ILOAD to 3, FLOAD to 4)

	@Modify("render", RENDER_WIDGET_DESC)
	fun patchRender(method: MethodNode) {
		if (hasCallback(method, "beginWidget")) return
		val draw = method.callsTo(hookSymbols, WIDGET, "renderWidget", RENDER_WIDGET_DESC, expected = 1).single()
		val loads = generateSequence(draw.previous) { it.previous }.filter { it.opcode >= 0 }.take(arguments.size).toList().asReversed()
		check(loads.map { it.opcode to (it as? VarInsnNode)?.`var` } == arguments) {
			"AbstractWidget.render no longer passes its own arguments to renderWidget"
		}
		val done = LabelNode()
		method.instructions.insertBefore(loads.first(), InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(callback("beginWidget", "($ANY$ANY)Z"))
			add(JumpInsnNode(IFNE, done))
		})
		method.instructions.insert(draw, InsnList().apply {
			add(done)
			add(FrameNode(F_SAME, 0, null, 0, null))
			add(callback("endWidget", "()V"))
		})
	}

	@JvmStatic
	fun beginWidget(widget: Any, graphics: Any): Boolean = Minecraft12110Widgets.begin(widget, graphics)

	@JvmStatic
	fun endWidget() = Minecraft12110Widgets.end()
}
