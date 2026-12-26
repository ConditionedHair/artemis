package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Splash
import com.github.conditioner.artemis.ui.theme.colorScheme
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/LoadingOverlay")
internal object LoadingOverlayInjector : Injector() {
	private const val RELOAD_INSTANCE = "net/minecraft/server/packs/resources/ReloadInstance"
	private const val ARGB = "net/minecraft/util/ARGB"
	private const val BACKGROUNDS = 3

	@Modify("render", "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V")
	fun patchRender(method: MethodNode) {
		if (hasCallback(method, "progress")) return
		val actualProgress = method.calls(
			hookSymbols[RELOAD_INSTANCE], hookSymbols.method(RELOAD_INSTANCE, "getActualProgress", "()F"), "()F",
		).single()
		val logoTint = method.calls(hookSymbols[ARGB], hookSymbols.method(ARGB, "white", "(F)I"), "(F)I").single()
		val backgrounds = method.calls("java/util/function/IntSupplier", "getAsInt", "()I")
		check(backgrounds.size == BACKGROUNDS) { "Expected $BACKGROUNDS loading backgrounds, found ${backgrounds.size}" }

		method.instructions.insert(actualProgress, InsnList().apply {
			add(InsnNode(DUP))
			add(callback("progress", "(F)V"))
		})
		method.instructions.insert(logoTint, InsnList().apply {
			add(InsnNode(POP))
			add(InsnNode(ICONST_0))
		})
		for (background in backgrounds) {
			method.instructions.insert(background, InsnList().apply {
				add(InsnNode(POP))
				add(LdcInsnNode(colorScheme.ink.rgb))
			})
		}
	}

	@Modify("drawProgressBar", "(Lnet/minecraft/client/gui/GuiGraphics;IIIIF)V")
	fun patchDrawProgressBar(method: MethodNode) {
		method.instructions.clear()
		method.tryCatchBlocks.clear()
		method.localVariables?.clear()
		method.instructions.add(InsnNode(RETURN))
	}

	@JvmStatic
	fun progress(value: Float) = Minecraft12110Splash.report(value)

	@JvmStatic
	@Inject("tick", "()V", At("INVOKE", target = "net/minecraft/Util;getMillis()J", shift = At.Shift.BEFORE))
	fun complete() = Minecraft12110Splash.complete()

	private fun MethodNode.calls(owner: String, name: String, desc: String): List<MethodInsnNode> =
		instructions.toArray().filterIsInstance<MethodInsnNode>().filter { it.owner == owner && it.name == name && it.desc == desc }
}
