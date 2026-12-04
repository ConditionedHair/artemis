package com.github.conditioner.artemis.agent

import java.lang.instrument.ClassFileTransformer
import java.security.ProtectionDomain
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode

/** Early, game-linkage-free hooks. The renderer alone owns activation and GL state. */
class StartupSplashTransformer : ClassFileTransformer {
	override fun transform(
		loader: ClassLoader?,
		name: String?,
		type: Class<*>?,
		domain: ProtectionDomain?,
		bytes: ByteArray,
	): ByteArray? {
		val target =
			when (name) {
				"ave", "net/minecraft/client/Minecraft" -> 0
				"bmh", "net/minecraft/client/renderer/texture/TextureMap" -> 1
				"bot", "net/minecraft/client/resources/model/ModelBakery" -> 2
				"bnn", "net/minecraft/client/resources/SimpleReloadableResourceManager" -> 3
				else -> return null
			}
		val node = ClassNode()
		ClassReader(bytes).accept(node, 0)
		val obfuscated = name!!.indexOf('/') < 0
		var changed = false
		for (method in node.methods) {
			// Also tolerate a transformer chain handing us our already-patched output.
			if (method.instructions.any { it is MethodInsnNode && it.owner == SPLASH }) continue
			if (target == 0) {
				if (
					method.name == (if (obfuscated) "a" else "drawSplashScreen") &&
					method.desc ==
					(if (obfuscated) "(Lbmj;)V"
					else "(Lnet/minecraft/client/renderer/texture/TextureManager;)V")
				) {
					method.instructions.clear()
					method.tryCatchBlocks.clear()
					method.localVariables?.clear()
					method.visibleLocalVariableAnnotations?.clear()
					method.invisibleLocalVariableAnnotations?.clear()
					method.instructions.add(stage(1))
					method.instructions.add(InsnNode(Opcodes.RETURN))
					changed = true
				} else if (
					method.name == (if (obfuscated) "am" else "startGame") &&
					method.desc == "()V"
				) {
					changed = patchStartup(node.name, method, obfuscated) || changed
				}
			} else if (pulseMethod(target, method, obfuscated)) {
				pulseLoops(method)
				changed = true
			}
		}
		if (!changed) return null
		// Net-zero calls preserve original frames and exception ranges, with no game class loading.
		return ClassWriter(ClassWriter.COMPUTE_MAXS).also(node::accept).toByteArray()
	}

	private fun patchStartup(owner: String, method: MethodNode, obfuscated: Boolean): Boolean {
		var changed = false
		for (instruction in method.instructions.toArray()) {
			when {
				instruction is MethodInsnNode &&
					instruction.owner == owner &&
					instruction.name == (if (obfuscated) "ap" else "createDisplay") &&
					instruction.desc == "()V" -> {
					method.instructions.insert(instruction, stage(0))
					changed = true
				}
				instruction is TypeInsnNode && instruction.opcode == Opcodes.NEW &&
					instruction.desc ==
					(if (obfuscated) "bmh" else "net/minecraft/client/renderer/texture/TextureMap") -> {
					method.instructions.insertBefore(instruction, stage(2))
					changed = true
				}
				instruction is MethodInsnNode &&
					instruction.owner ==
					(if (obfuscated) "bng"
					else "net/minecraft/client/resources/IReloadableResourceManager") &&
					instruction.name == (if (obfuscated) "a" else "registerReloadListener") &&
					instruction.desc ==
					(if (obfuscated) "(Lbnj;)V"
					else "(Lnet/minecraft/client/resources/IResourceManagerReloadListener;)V") -> {
					var argument = instruction.previous
					while (argument != null && argument.opcode < 0) argument = argument.previous
					if (
						argument is FieldInsnNode && argument.opcode == Opcodes.GETFIELD &&
						argument.owner == owner &&
						argument.name == (if (obfuscated) "aP" else "modelManager") &&
						argument.desc ==
						(if (obfuscated) "Lbou;"
						else "Lnet/minecraft/client/resources/model/ModelManager;")
					) {
						method.instructions.insert(instruction, stage(3))
						changed = true
					}
				}
				instruction is MethodInsnNode &&
					instruction.owner == owner &&
					instruction.name == (if (obfuscated) "a" else "displayGuiScreen") &&
					instruction.desc ==
					(if (obfuscated) "(Laxu;)V"
					else "(Lnet/minecraft/client/gui/GuiScreen;)V") -> {
					method.instructions.insertBefore(instruction, stage(4))
					changed = true
				}
				instruction.opcode == Opcodes.RETURN -> {
					method.instructions.insertBefore(instruction, call("finish"))
					changed = true
				}
			}
		}
		return changed
	}

	private fun pulseMethod(target: Int, method: MethodNode, obfuscated: Boolean): Boolean {
		val resource = if (obfuscated) "Lbni;" else "Lnet/minecraft/client/resources/IResourceManager;"
		return when (target) {
			1 ->
				(method.name == (if (obfuscated) "b" else "loadTextureAtlas") &&
					method.desc == "($resource)V") ||
					(method.name == (if (obfuscated) "a" else "loadSprites") &&
						method.desc ==
						(if (obfuscated) "(Lbni;Lbmb;)V"
						else "($resource" + "Lnet/minecraft/client/renderer/texture/IIconCreator;)V"))
			// Instance-only model loading/baking. Constructors, static initialisation and synthetic
			// accessors stay untouched, and no stage hook can reactivate a later resource reload.
			2 ->
				method.name != "<init>" && method.name != "<clinit>" &&
					method.access and (Opcodes.ACC_STATIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_NATIVE) == 0
			3 ->
				(method.name == (if (obfuscated) "a" else "reloadResources") &&
					method.desc == "(Ljava/util/List;)V") ||
					(method.name == (if (obfuscated) "c" else "notifyReloadListeners") &&
						method.desc == "()V") ||
					(method.name == (if (obfuscated) "a" else "reloadResourcePack") &&
						method.desc ==
						(if (obfuscated) "(Lbnk;)V"
						else "(Lnet/minecraft/client/resources/IResourcePack;)V"))
			else -> false
		}
	}

	private fun pulseLoops(method: MethodNode) {
		val original = method.instructions.toArray()
		val positions = original.withIndex().associate { it.value to it.index }
		method.instructions.insert(call("pulse"))
		for ((index, instruction) in original.withIndex()) {
			if (instruction is JumpInsnNode && (positions[instruction.label] ?: index) < index) {
				// Insert before the branch, not its target label, so existing frames remain valid.
				// A conditional's operands remain on the stack across this ()V call.
				method.instructions.insertBefore(instruction, call("pulse"))
			}
		}
	}

	private fun stage(value: Int) =
		InsnList().apply {
			add(InsnNode(Opcodes.ICONST_0 + value))
			add(MethodInsnNode(Opcodes.INVOKESTATIC, SPLASH, "stage", "(I)V", false))
		}

	private fun call(name: String) =
		MethodInsnNode(Opcodes.INVOKESTATIC, SPLASH, name, "()V", false)

	private companion object {
		const val SPLASH = "com/github/conditioner/artemis/loading/StartupSplash"
	}
}
