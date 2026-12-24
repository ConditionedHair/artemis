package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.event.impl.KeyPressEvent
import com.github.conditioner.artemis.event.impl.KeyReleaseEvent
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.platform.minecraft189.LoadingStage
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash
import com.github.conditioner.artemis.platform.minecraft189.ui.ArtemisScreen
import net.minecraft.client.Minecraft
import net.minecraft.crash.CrashReport
import net.minecraft.util.ReportedException
import org.lwjgl.input.Keyboard
import org.objectweb.asm.Opcodes.ALOAD
import org.objectweb.asm.Opcodes.ASTORE
import org.objectweb.asm.Opcodes.BIPUSH
import org.objectweb.asm.Opcodes.CHECKCAST
import org.objectweb.asm.Opcodes.ICONST_0
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Opcodes.IRETURN
import org.objectweb.asm.Opcodes.PUTFIELD
import org.objectweb.asm.Opcodes.RETURN
import org.objectweb.asm.Type
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	private const val VANILLA_MENU_FRAMERATE = 30
	private const val MENU_FRAMERATE = 60

	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() {
		ArtemisClient.initialize("1.8.9", clientMappings)
	}

	@Modify("displayGuiScreen", "(Lnet/minecraft/client/gui/GuiScreen;)V")
	fun patchDisplayGuiScreen(method: MethodNode) {
		if (hasCallback(method, "replaceScreen")) return
		method.requireInstructionFirst("Minecraft.displayGuiScreen")
		method.instructions.insert(
			InsnList().apply {
				add(VarInsnNode(ALOAD, 1))
				add(callback("replaceScreen", "(Ljava/lang/Object;)Ljava/lang/Object;"))
				add(TypeInsnNode(CHECKCAST, hookSymbols["net/minecraft/client/gui/GuiScreen"]))
				add(VarInsnNode(ASTORE, 1))
			},
		)
	}

	@JvmStatic
	fun replaceScreen(screen: Any?): Any? = ArtemisScreen.replacing(screen)

	@Modify("drawSplashScreen", "(Lnet/minecraft/client/renderer/texture/TextureManager;)V")
	fun patchDrawSplashScreen(method: MethodNode) {
		if (hasCallback(method, "beginSplash")) return
		val updateDisplay = hookSymbols.method("net/minecraft/client/Minecraft", "updateDisplay", "()V")
		check(method.instructions.any { it is MethodInsnNode && it.name == updateDisplay && it.desc == "()V" }) {
			"Expected drawSplashScreen to show its frame"
		}
		method.instructions.clear()
		method.tryCatchBlocks.clear()
		method.localVariables?.clear()
		method.instructions.add(callback("beginSplash", "()V"))
		method.instructions.add(InsnNode(RETURN))
	}

	@JvmStatic
	fun beginSplash() = Minecraft189Splash.begin()

	@JvmStatic
	@Inject("startGame", "()V", At("INVOKE", target = "net/minecraft/client/renderer/entity/RenderItem;<init>(Lnet/minecraft/client/renderer/texture/TextureManager;Lnet/minecraft/client/resources/model/ModelManager;)V", shift = At.Shift.BEFORE))
	fun beforeItemRenderer() = Minecraft189Splash.advance(LoadingStage.RENDERERS)

	@JvmStatic
	@Inject("startGame", "()V", At("INVOKE", target = "net/minecraft/client/renderer/RenderGlobal;<init>(Lnet/minecraft/client/Minecraft;)V", shift = At.Shift.BEFORE))
	fun beforeWorldRenderer() = Minecraft189Splash.advance(LoadingStage.RENDERERS)

	@JvmStatic
	@Inject("startGame", "()V", At("RETURN"))
	fun afterStartup() = Minecraft189Splash.complete()

	@JvmStatic
	@Inject("runGameLoop", "()V", At("INVOKE", target = "net/minecraft/client/Minecraft;updateDisplay()V", shift = At.Shift.BEFORE))
	fun drawSplashEnding() = Minecraft189Splash.drawEnding()

	@Modify("runTick", "()V")
	fun patchRunTick(method: MethodNode) {
		method.redirectInputPolling()
	}

	@Modify("clickMouse", "()V")
	fun patchClickMouse(method: MethodNode) {
		val owner = hookSymbols["net/minecraft/client/Minecraft"]
		val counter = hookSymbols.field("net/minecraft/client/Minecraft", "leftClickCounter")
		method.instructions
			.filterIsInstance<FieldInsnNode>()
			.filter { it.opcode == PUTFIELD && it.owner == owner && it.name == counter && it.desc == "I" }
			.mapNotNull { store -> (store.previous as? IntInsnNode)?.takeIf { it.opcode == BIPUSH && it.operand == 10 } }
			.forEach { method.instructions.set(it, InsnNode(ICONST_0)) }
	}

	@Modify("getLimitFramerate", "()I")
	fun patchGetLimitFramerate(method: MethodNode) {
		method.instructions
			.filterIsInstance<IntInsnNode>()
			.filter { it.opcode == BIPUSH && it.operand == VANILLA_MENU_FRAMERATE && it.next?.opcode == IRETURN }
			.forEach {
				method.instructions.set(
					it,
					callback("menuFramerateLimit", "()I"),
				)
			}
	}

	@JvmStatic
	fun menuFramerateLimit(): Int =
		Minecraft.getMinecraft().gameSettings.limitFramerate.coerceAtMost(MENU_FRAMERATE)

	@Modify("loadWorld", "(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V")
	fun patchLoadWorld(method: MethodNode) {
		method.removeExplicitGc()
	}

	@Modify("launchIntegratedServer", "(Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/world/WorldSettings;)V")
	fun patchLaunchIntegratedServer(method: MethodNode) {
		method.removeExplicitGc()
	}

	@JvmStatic
	@Inject("rightClickMouse", "()V", At("HEAD"))
	fun onUse() {
		Minecraft189EnderChestTracker.onUse()
	}

	@JvmStatic
	@Inject("runGameLoop", "()V", At("INVOKE", target = "net/minecraft/client/Minecraft;checkGLError(Ljava/lang/String;)V", shift = At.Shift.BEFORE, ordinal = 0))
	fun handleScreenInputEachFrame() {
		val screen = Minecraft.getMinecraft().currentScreen ?: return
		try {
			screen.handleInput()
		} catch (failure: Throwable) {
			throw ReportedException(CrashReport.makeCrashReport(failure, "Updating screen events"))
		}
	}

	@JvmStatic
	@Inject("runTick", "()V", At("RETURN"))
	fun tick() {
		TickEvent().call()
	}

	@JvmStatic
	@Inject("dispatchKeypresses", "()V", At("HEAD"))
	fun onKeyPress() {
		val key = InputCodes.KeyMapping.fromCode(Keyboard.getEventKey(), InputCodes.LwjglVersion.LWJGL2)
		if (Keyboard.getEventKeyState()) {
			KeyPressEvent(key, Keyboard.getEventCharacter(), Keyboard.isRepeatEvent()).call()
		} else {
			KeyReleaseEvent(key).call()
		}
	}

	@JvmStatic
	fun nextMouseEvent(): Boolean = Minecraft189Input.nextMouseEvent()

	@JvmStatic
	fun nextKeyboardEvent(): Boolean = Minecraft189Input.nextKeyboardEvent()

	@JvmStatic
	@Inject("shutdownMinecraftApplet", "()V", At("HEAD"))
	fun close() {
		CloseGameEvent().call()
	}
}

private fun MethodNode.removeExplicitGc() {
	instructions
		.filterIsInstance<MethodInsnNode>()
		.filter { it.opcode == INVOKESTATIC && it.owner == "java/lang/System" && it.name == "gc" && it.desc == "()V" }
		.forEach(instructions::remove)
}

internal fun MethodNode.redirectInputPolling() {
	instructions
		.filterIsInstance<MethodInsnNode>()
		.filter { it.opcode == INVOKESTATIC && it.name == "next" && it.desc == "()Z" }
		.forEach {
			it.name = when (it.owner) {
				"org/lwjgl/input/Mouse" -> "nextMouseEvent"
				"org/lwjgl/input/Keyboard" -> "nextKeyboardEvent"
				else -> return@forEach
			}
			it.owner = Type.getInternalName(MinecraftInjector::class.java)
		}
}
