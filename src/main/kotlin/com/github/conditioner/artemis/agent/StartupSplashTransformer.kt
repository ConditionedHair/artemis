package com.github.conditioner.artemis.agent

import com.github.conditioner.artemis.mapping.RuntimeMappings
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
		if (name == null) return null
		val target = TARGETS[name] ?: return null
		val mappings = RuntimeMappings.forClass(name)
		val node = ClassNode()
		ClassReader(bytes).accept(node, 0)
		var changed = false
		for (method in node.methods) {
			// Also tolerate a transformer chain handing us our already-patched output.
			if (method.instructions.any { it is MethodInsnNode && it.owner == SPLASH }) continue
			if (target == MINECRAFT) {
				if (
					method.matches(
						mappings,
						MINECRAFT,
						"drawSplashScreen",
						"(Lnet/minecraft/client/renderer/texture/TextureManager;)V",
					)
				) {
					method.instructions.clear()
					method.tryCatchBlocks.clear()
					method.localVariables?.clear()
					method.visibleLocalVariableAnnotations?.clear()
					method.invisibleLocalVariableAnnotations?.clear()
					method.instructions.add(stage(1))
					method.instructions.add(InsnNode(Opcodes.RETURN))
					changed = true
				} else if (method.matches(mappings, MINECRAFT, "startGame", "()V")) {
					changed = patchStartup(method, mappings) || changed
				}
			} else if (pulseMethod(target, method, mappings)) {
				pulseLoops(method)
				changed = true
			}
		}
		if (!changed) return null
		// Net-zero calls preserve original frames and exception ranges, with no game class loading.
		return ClassWriter(ClassWriter.COMPUTE_MAXS).also(node::accept).toByteArray()
	}

	private fun patchStartup(method: MethodNode, mappings: RuntimeMappings): Boolean {
		var changed = false
		for (instruction in method.instructions.toArray()) {
			when {
				instruction is MethodInsnNode &&
					instruction.matches(mappings, MINECRAFT, "createDisplay", "()V") -> {
					method.instructions.insert(instruction, stage(0))
					changed = true
				}
				instruction is TypeInsnNode && instruction.opcode == Opcodes.NEW &&
					instruction.desc == mappings[TEXTURE_MAP] -> {
					method.instructions.insertBefore(instruction, stage(2))
					changed = true
				}
				instruction is MethodInsnNode &&
					instruction.matches(
						mappings,
						"net/minecraft/client/resources/IReloadableResourceManager",
						"registerReloadListener",
						"(Lnet/minecraft/client/resources/IResourceManagerReloadListener;)V",
					) -> {
					var argument = instruction.previous
					while (argument != null && argument.opcode < 0) argument = argument.previous
					if (
						argument is FieldInsnNode && argument.opcode == Opcodes.GETFIELD &&
						argument.owner == mappings[MINECRAFT] &&
						argument.name == mappings.field(MINECRAFT, "modelManager") &&
						argument.desc == mappings.descriptor("Lnet/minecraft/client/resources/model/ModelManager;")
					) {
						method.instructions.insert(instruction, stage(3))
						changed = true
					}
				}
				instruction is MethodInsnNode &&
					instruction.matches(
						mappings,
						MINECRAFT,
						"displayGuiScreen",
						"(Lnet/minecraft/client/gui/GuiScreen;)V",
					) -> {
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

	private fun pulseMethod(target: String, method: MethodNode, mappings: RuntimeMappings): Boolean =
		when (target) {
			TEXTURE_MAP ->
				method.matches(mappings, target, "loadTextureAtlas", "(Lnet/minecraft/client/resources/IResourceManager;)V") ||
					method.matches(
						mappings,
						target,
						"loadSprites",
						"(Lnet/minecraft/client/resources/IResourceManager;Lnet/minecraft/client/renderer/texture/IIconCreator;)V",
					)
			// Instance-only model loading/baking. Constructors, static initialisation and synthetic
			// accessors stay untouched, and no stage hook can reactivate a later resource reload.
			MODEL_BAKERY ->
				method.name != "<init>" && method.name != "<clinit>" &&
					method.access and (Opcodes.ACC_STATIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_NATIVE) == 0
			RESOURCE_MANAGER ->
				method.matches(mappings, target, "reloadResources", "(Ljava/util/List;)V") ||
					method.matches(mappings, target, "notifyReloadListeners", "()V") ||
					method.matches(mappings, target, "reloadResourcePack", "(Lnet/minecraft/client/resources/IResourcePack;)V")
			else -> false
		}

	private fun MethodNode.matches(mappings: RuntimeMappings, owner: String, name: String, descriptor: String) =
		this.name == mappings.method(owner, name, descriptor) && desc == mappings.descriptor(descriptor)

	private fun MethodInsnNode.matches(mappings: RuntimeMappings, owner: String, name: String, descriptor: String) =
		this.owner == mappings[owner] && this.name == mappings.method(owner, name, descriptor) &&
			desc == mappings.descriptor(descriptor)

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
		const val MINECRAFT = "net/minecraft/client/Minecraft"
		const val TEXTURE_MAP = "net/minecraft/client/renderer/texture/TextureMap"
		const val MODEL_BAKERY = "net/minecraft/client/resources/model/ModelBakery"
		const val RESOURCE_MANAGER = "net/minecraft/client/resources/SimpleReloadableResourceManager"
		val TARGETS =
			listOf(MINECRAFT, TEXTURE_MAP, MODEL_BAKERY, RESOURCE_MANAGER)
				.flatMap { readable ->
					listOf(
						RuntimeMappings.named[readable] to readable,
						RuntimeMappings.obfuscated[readable] to readable,
					)
				}
				.toMap()
	}
}
