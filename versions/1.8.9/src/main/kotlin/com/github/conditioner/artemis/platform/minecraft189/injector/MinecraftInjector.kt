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
import com.github.conditioner.artemis.input.MouseEventDispatcher
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.BIPUSH
import org.objectweb.asm.Opcodes.ICONST_0
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Opcodes.PUTFIELD
import org.objectweb.asm.Type
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.IntInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	private val previousButtonStates = BooleanArray(15)
	private var prevX = 0
	private var prevY = 0

	/** Initializes Artemis on the game thread before anything else in the client runs. */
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

	/**
	 * Permanent hit-delay fix: a left click that hits nothing no longer sets a 10-tick
	 * `leftClickCounter` before the next attack. The 10000-tick focus guard from
	 * `setIngameFocus` is kept, so the click that regains focus still does not attack.
	 */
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

	/**
	 * Permanent MemoryFix port: no explicit full GC while loading or leaving a world, which stalls
	 * the game thread for seconds with a large heap. The out-of-memory recovery in `run` and
	 * `freeMemory` keeps its collections.
	 */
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

	@Inject(name = "runTick", at = At("RETURN"))
	@JvmStatic
	fun callTickEvent() {
		TickEvent().call()
		val mouse = ClassAccess.getAccess("org.lwjgl.input.Mouse")!!
		previousButtonStates.indices.forEach {
			val pressed =
				mouse
					.getMethod("isButtonDown", Int::class.javaPrimitiveType!!)!!
					.invoke(null, it) as Boolean
			if (pressed != previousButtonStates[it]) {
				MouseEventDispatcher.buttonChanged(it, pressed)
				previousButtonStates[it] = pressed
			}
		}
		val mouseX = mouse.getMethod("getX")!!.invoke(null) as Int
		val mouseY = mouse.getMethod("getY")!!.invoke(null) as Int
		if (mouseX != prevX || mouseY != prevY) {
			prevX = mouseX
			prevY = mouseY
			MouseEventDispatcher.moved()
		}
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

/** `System.gc()` takes and leaves nothing on the stack, so dropping the call needs no frame change. */
private fun MethodNode.removeExplicitGc() {
	instructions
		.filterIsInstance<MethodInsnNode>()
		.filter { it.opcode == INVOKESTATIC && it.owner == "java/lang/System" && it.name == "gc" && it.desc == "()V" }
		.forEach(instructions::remove)
}

/** Observe each consumed raw input event once without changing existing UI event delivery. */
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
