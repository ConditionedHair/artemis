package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.StartGameEvent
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
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.reflection.ClassAccess
import net.minecraft.client.Minecraft
import net.minecraft.crash.CrashReport
import net.minecraft.util.ReportedException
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

	@Inject(name = "run", at = At("HEAD"))
	@JvmStatic
	fun initializeClient() {
		ArtemisClient.initialize("1.8.9", clientMappings)
	}

	@Inject(name = "startGame", at = At("RETURN"))
	@JvmStatic
	fun callStartGameEvent() {
		StartGameEvent().call()
	}

	@Modify(name = "runTick")
	@JvmStatic
	fun transformRunTick(method: MethodNode) {
		method.redirectInputPolling()
	}

	@Modify(name = "clickMouse")
	@JvmStatic
	fun removeMissPenalty(method: MethodNode) {
		val owner = hookSymbols["net/minecraft/client/Minecraft"]
		val counter = hookSymbols.field("net/minecraft/client/Minecraft", "leftClickCounter")
		method.instructions
			.filterIsInstance<FieldInsnNode>()
			.filter { it.opcode == PUTFIELD && it.owner == owner && it.name == counter && it.desc == "I" }
			.mapNotNull { store -> (store.previous as? IntInsnNode)?.takeIf { it.opcode == BIPUSH && it.operand == 10 } }
			.forEach { method.instructions.set(it, InsnNode(ICONST_0)) }
	}

	@Modify(name = "getLimitFramerate", desc = "()I")
	@JvmStatic
	fun raiseMenuFramerate(method: MethodNode) {
		method.instructions
			.filterIsInstance<IntInsnNode>()
			.filter { it.opcode == BIPUSH && it.operand == VANILLA_MENU_FRAMERATE && it.next?.opcode == IRETURN }
			.forEach {
				method.instructions.set(
					it,
					MethodInsnNode(
						INVOKESTATIC,
						Type.getInternalName(MinecraftInjector::class.java),
						"menuFramerateLimit",
						"()I",
						false,
					),
				)
			}
	}

	@JvmStatic
	fun menuFramerateLimit(): Int =
		Minecraft.getMinecraft().gameSettings.limitFramerate.coerceAtMost(MENU_FRAMERATE)

	@Modify(name = "loadWorld", desc = "(Lnet/minecraft/client/multiplayer/WorldClient;Ljava/lang/String;)V")
	@JvmStatic
	fun removeLoadWorldGc(method: MethodNode) {
		method.removeExplicitGc()
	}

	@Modify(name = "launchIntegratedServer", desc = "(Ljava/lang/String;Ljava/lang/String;Lnet/minecraft/world/WorldSettings;)V")
	@JvmStatic
	fun removeIntegratedServerGc(method: MethodNode) {
		method.removeExplicitGc()
	}

	@Inject(name = "rightClickMouse", at = At("HEAD"))
	@JvmStatic
	fun onUse() {
		Minecraft189EnderChestTracker.onUse()
	}

	@Inject(
		name = "runGameLoop",
		at = At(
			"INVOKE",
			target = "net/minecraft/client/Minecraft;checkGLError(Ljava/lang/String;)V",
			shift = At.Shift.BEFORE,
			ordinal = 0,
		),
	)
	@JvmStatic
	fun handleScreenInputEachFrame() {
		val screen = Minecraft.getMinecraft().currentScreen ?: return
		try {
			screen.handleInput()
		} catch (failure: Throwable) {
			throw ReportedException(CrashReport.makeCrashReport(failure, "Updating screen events"))
		}
	}

	@Inject(name = "runTick", at = At("RETURN"))
	@JvmStatic
	fun callTickEvent() {
		TickEvent().call()
	}

	@Inject(name = "runTick", at = At("INVOKE", target = "org/lwjgl/input/Mouse;getEventButton()I", shift = At.Shift.BEFORE))
	@JvmStatic
	fun onClick() {
		ClassAccess.getAccess("org.lwjgl.input.Mouse")
	}

	@Inject(name = "dispatchKeypresses", at = At("HEAD"))
	@JvmStatic
	fun onKeyPress() {
		val keyboard = ClassAccess.getAccess("org.lwjgl.input.Keyboard")!!
		val pressed = keyboard.getMethod("getEventKeyState")!!.invoke(null) as Boolean
		val keyCode = keyboard.getMethod("getEventKey")!!.invoke(null) as Int
		val key = InputCodes.KeyMapping.getKeyMapping(keyCode, InputCodes.LwjglVersion.LWJGL2)
		if (pressed) {
			val character = keyboard.getMethod("getEventCharacter")!!.invoke(null) as Char
			val repeated = keyboard.getMethod("isRepeatEvent")!!.invoke(null) as Boolean
			KeyPressEvent(key, character, repeated).call()
		} else {
			KeyReleaseEvent(key).call()
		}
	}

	@Inject(name = "shutdownMinecraftApplet", at = At("HEAD"))
	@JvmStatic
	fun callCloseGameEvent() {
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
			it.owner = Type.getInternalName(KeystrokesInput::class.java)
		}
}
