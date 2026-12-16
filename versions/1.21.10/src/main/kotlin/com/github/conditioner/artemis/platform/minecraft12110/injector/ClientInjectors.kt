package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() = ClientCallbacks.start()

	@JvmStatic
	@Inject("tick", "()V", At("RETURN"))
	fun tick() = ClientCallbacks.tick()
}

@Hook("net/minecraft/client/KeyboardHandler")
internal object KeyboardHandlerInjector : Injector() {
	@Modify("keyPress", "(JILnet/minecraft/client/input/KeyEvent;)V")
	fun keyPress(method: MethodNode) {
		// At some returns vanilla has repurposed the argument slots.
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(LLOAD, 1))
			add(VarInsnNode(ILOAD, 3))
			add(VarInsnNode(ALOAD, 4))
			add(MethodInsnNode(INVOKESTATIC, Type.getInternalName(ClientCallbacks::class.java), "keyPress", "(JILjava/lang/Object;)V", false))
		})
	}
}

@Hook("net/minecraft/client/renderer/GameRenderer")
internal object GameRendererInjector : Injector() {
	@Modify("render", "(Lnet/minecraft/client/DeltaTracker;Z)V")
	fun render(method: MethodNode) {
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val begin = calls.single { it.owner == "gdd" && it.name == "<init>" }
		val store = generateSequence(begin.next) { it.next }.first { it.opcode >= 0 } as VarInsnNode
		check(store.opcode == ASTORE) { "Expected GameRenderer to save the new GuiGraphics" }
		val flush = calls.single { it.owner == "gjx" && it.name == "a" && it.desc == "(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V" }
		check(method.instructions.indexOf(store) < method.instructions.indexOf(flush))
		method.instructions.insertBefore(flush, InsnList().apply {
			add(VarInsnNode(ALOAD, store.`var`))
			add(MethodInsnNode(INVOKESTATIC, Type.getInternalName(ClientCallbacks::class.java), "render", "(Ljava/lang/Object;)V", false))
		})
	}
}


@Hook("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen")
internal object AbstractContainerScreenInjector : Injector() {
	@Modify("removed", "()V")
	fun removed(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(MethodInsnNode(INVOKESTATIC, Type.getInternalName(ClientCallbacks::class.java), "containerClosed", "(Ljava/lang/Object;)V", false))
		})
	}
}

@Hook("net/minecraft/client/MouseHandler")
internal object MouseHandlerInjector : Injector() {
	@Modify("onButton", "(JLnet/minecraft/client/input/MouseButtonInfo;I)V")
	fun onButton(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(LLOAD, 1))
			add(VarInsnNode(ALOAD, 3))
			add(VarInsnNode(ILOAD, 4))
			add(callback("mouseButton", "(JLjava/lang/Object;I)V"))
		})
	}

	/** Reads the deltas vanilla is about to consume. Field names are the runtime (obfuscated) ones. */
	@Modify("turnPlayer", "(D)V")
	fun turnPlayer(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, "gaa", "r", "D"))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, "gaa", "s", "D"))
			add(callback("turnPlayer", "(DD)V"))
		})
	}
}

@Hook("net/minecraft/world/entity/LivingEntity")
internal object LivingEntityInjector : Injector() {
	@Modify("jumpFromGround", "()V")
	fun jumpFromGround(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("jump", "(Ljava/lang/Object;)V"))
		})
	}
}

private fun callback(name: String, desc: String) =
	MethodInsnNode(INVOKESTATIC, Type.getInternalName(ClientCallbacks::class.java), name, desc, false)

/** Every local attack passes here on the client, before the packet is sent. */
@Hook("net/minecraft/client/multiplayer/MultiPlayerGameMode")
internal object MultiPlayerGameModeInjector : Injector() {
	@Modify("attack", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V")
	fun attack(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ALOAD, 1))
			add(callback("attack", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}
}

/** Vanilla builds this tick's Input record here; the sneak and sprint key states pass through Artemis first. */
@Hook("net/minecraft/client/player/KeyboardInput")
internal object KeyboardInputInjector : Injector() {
	@Modify("tick", "()V")
	fun tick(method: MethodNode) {
		val reads = method.instructions.toArray().filterIsInstance<FieldInsnNode>().filter { it.owner == "gad" && it.opcode == GETFIELD }
		for ((field, name) in listOf("y" to "sneakKey", "z" to "sprintKey")) {
			val read = reads.single { it.name == field && it.desc == "Lfzx;" }
			val isDown = generateSequence(read.next) { it.next }.first { it.opcode >= 0 } as? MethodInsnNode
			check(isDown?.owner == "fzx" && isDown.name == "f" && isDown.desc == "()Z") { "Expected KeyMapping.isDown after Options.$field" }
			method.instructions.insert(isDown, callback(name, "(Z)Z"))
		}
	}
}

/**
 * Chat lines and the queued-message indicator draw through GuiGraphics.drawString's implicit-shadow
 * overloads. Each becomes the explicit-shadow overload, with the flag read from Chat Optimizations.
 * Every method is scanned because the line text is drawn inside a render lambda.
 */
@Hook("net/minecraft/client/gui/components/ChatComponent")
internal object ChatComponentInjector : Injector() {
	private val shadowed = setOf("(Lgda;Lbes;III)V", "(Lgda;Lxx;III)V")

	@Modify("*")
	fun drawText(method: MethodNode) {
		for (draw in method.instructions.toArray().filterIsInstance<MethodInsnNode>()) {
			if (draw.owner != "gdd" || draw.name != "b" || draw.desc !in shadowed) continue
			method.instructions.insertBefore(draw, callback("chatTextShadow", "()Z"))
			draw.name = "a"
			draw.desc = draw.desc.replace("III)V", "IIIZ)V")
		}
	}
}

/** Direct port of 1.8.9's canRenderName patch: only the F1 operand and the camera comparison change. */
@Hook("net/minecraft/client/renderer/entity/LivingEntityRenderer")
internal object LivingEntityRendererInjector : Injector() {
	@Modify("shouldShowName", "(Lnet/minecraft/world/entity/LivingEntity;D)Z")
	fun shouldShowName(method: MethodNode) {
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val gui = calls.single { it.owner == "fzz" && it.name == "S" && it.desc == "()Z" }
		val camera = calls.single { it.owner == "fzz" && it.name == "au" && it.desc == "()Lcdv;" }
		val comparison = generateSequence(camera.next) { it.next }.first { it.opcode >= 0 } as JumpInsnNode
		check(comparison.opcode == IF_ACMPEQ) { "Expected the camera-entity comparison" }
		method.instructions.insert(gui, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagGuiEnabled", "(ZLjava/lang/Object;)Z"))
		})
		// Stack is [entity, camera]; the callback's true takes vanilla's "same entity" exit.
		method.instructions.insert(camera, callback("nametagIsCamera", "(Ljava/lang/Object;Ljava/lang/Object;)Z"))
		comparison.opcode = IFNE
	}
}

/** Every renderer's name decision is stored here, including those that bypass LivingEntityRenderer. */
@Hook("net/minecraft/client/renderer/entity/EntityRenderer")
internal object EntityRendererInjector : Injector() {
	@Modify("extractRenderState", "(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V")
	fun extractRenderState(method: MethodNode) {
		val show = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.owner == "hnx" && it.name == "a" && it.desc == "(Lcdv;D)Z" }
		method.instructions.insert(show, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("nametagVisible", "(ZLjava/lang/Object;)Z"))
		})
	}
}

/** Brackets the preview's render-state extraction, the 1.21.10 counterpart of 1.8.9's inventory draw. */
@Hook("net/minecraft/client/gui/screens/inventory/InventoryScreen")
internal object InventoryScreenInjector : Injector() {
	@Modify(
		"renderEntityInInventory",
		"(Lnet/minecraft/client/gui/GuiGraphics;IIIIFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/world/entity/LivingEntity;)V",
	)
	fun renderEntityInInventory(method: MethodNode) {
		val create = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.opcode == INVOKEVIRTUAL && it.owner == "hnx" && it.name == "b" && it.desc == "(Lcdv;F)Lhuk;" }
		method.instructions.insert(create, TypeInsnNode(CHECKCAST, "huk"))
		method.instructions.set(create, callback("inventoryRenderState", "(Ljava/lang/Object;Ljava/lang/Object;F)Ljava/lang/Object;"))
	}
}

/**
 * The single funnel for name and scoreboard labels. Artemis replaces the attachment argument with null
 * for labels it paints itself, so vanilla's own null-attachment return skips them without a new branch.
 */
@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer\$Storage")
internal object NameTagStorageInjector : Injector() {
	@Modify(
		"add",
		"(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZIDLnet/minecraft/client/renderer/state/CameraRenderState;)V",
	)
	fun add(method: MethodNode) {
		val first = generateSequence(method.instructions.first) { it.next }.first { it.opcode >= 0 } as VarInsnNode
		check(first.opcode == ALOAD && first.`var` == 2) { "Expected Storage.add to begin with its attachment null check" }
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ILOAD, 3))
			add(VarInsnNode(ALOAD, 4))
			add(VarInsnNode(ILOAD, 5))
			add(VarInsnNode(ILOAD, 6))
			add(VarInsnNode(DLOAD, 7))
			add(VarInsnNode(ALOAD, 9))
			add(callback("nametagSubmit", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;ILjava/lang/Object;ZIDLjava/lang/Object;)Ljava/lang/Object;"))
			add(TypeInsnNode(CHECKCAST, "foh"))
			add(VarInsnNode(ASTORE, 2))
		})
	}

	@Modify("clear", "()V")
	fun clear(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("nametagsCleared", "(Ljava/lang/Object;)V"))
		})
	}
}

/**
 * Artemis labels paint from the same collection, buffers and font. HEAD, not RETURN: vanilla's frame at
 * the final return declares every local dead. Order is moot, because while the module is enabled Artemis
 * takes every label and vanilla's lists stay empty, and while it is disabled Artemis has none.
 */
@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer")
internal object NameTagFeatureRendererInjector : Injector() {
	@Modify(
		"render",
		"(Lnet/minecraft/client/renderer/SubmitNodeCollection;Lnet/minecraft/client/renderer/MultiBufferSource\$BufferSource;Lnet/minecraft/client/gui/Font;)V",
	)
	fun render(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ALOAD, 3))
			add(callback("nametagsRender", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}
}
