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
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input
import net.minecraft.client.Minecraft
import net.minecraft.crash.CrashReport
import net.minecraft.util.ReportedException
import org.lwjgl.input.Keyboard
import org.objectweb.asm.Opcodes.BIPUSH
import org.objectweb.asm.Opcodes.ICONST_0
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Opcodes.IRETURN
import org.objectweb.asm.Opcodes.PUTFIELD
import org.objectweb.asm.Type
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	private const val VANILLA_MENU_FRAMERATE = 30
	private const val MENU_FRAMERATE = 60

	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() {
		ArtemisClient.initialize("1.8.9", clientMappings)
	}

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
