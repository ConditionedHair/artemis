package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189StartupSplash
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode

private val SPLASH = Type.getInternalName(Minecraft189StartupSplash::class.java)
private const val MINECRAFT = "net/minecraft/client/Minecraft"
private const val TEXTURE_MAP = "net/minecraft/client/renderer/texture/TextureMap"

@Hook(MINECRAFT)
class MinecraftSplashInjector(private val symbols: RuntimeMappings) : Injector() {
	@Modify(name = "drawSplashScreen", desc = "(Lnet/minecraft/client/renderer/texture/TextureManager;)V")
	fun replaceSplash(method: MethodNode) {
		method.instructions.clear()
		method.tryCatchBlocks.clear()
		method.localVariables?.clear()
		method.visibleLocalVariableAnnotations?.clear()
		method.invisibleLocalVariableAnnotations?.clear()
		method.instructions.add(stage(1))
		method.instructions.add(InsnNode(Opcodes.RETURN))
	}

	@Modify(name = "startGame")
	fun startGame(method: MethodNode) {
		if (method.instructions.none { it is MethodInsnNode && it.owner == SPLASH }) patchStartup(method, symbols)
	}
}

@Hook(TEXTURE_MAP)
class TextureMapSplashInjector : Injector() {
	@Modify(name = "loadTextureAtlas", desc = "(Lnet/minecraft/client/resources/IResourceManager;)V")
	fun loadTextureAtlas(method: MethodNode) = pulseLoops(method)

	@Modify(name = "loadSprites", desc = "(Lnet/minecraft/client/resources/IResourceManager;Lnet/minecraft/client/renderer/texture/IIconCreator;)V")
	fun loadSprites(method: MethodNode) = pulseLoops(method)
}

@Hook("net/minecraft/client/resources/model/ModelBakery")
class ModelBakerySplashInjector : Injector() {
	@Modify(name = "*")
	fun loadModels(method: MethodNode) {
		if (method.name != "<init>" && method.name != "<clinit>" &&
			method.access and (Opcodes.ACC_STATIC or Opcodes.ACC_ABSTRACT or Opcodes.ACC_NATIVE) == 0) {
			pulseLoops(method)
		}
	}
}

@Hook("net/minecraft/client/resources/SimpleReloadableResourceManager")
class ResourceManagerSplashInjector : Injector() {
	@Modify(name = "reloadResources", desc = "(Ljava/util/List;)V")
	fun reloadResources(method: MethodNode) = pulseLoops(method)

	@Modify(name = "notifyReloadListeners")
	fun notifyReloadListeners(method: MethodNode) = pulseLoops(method)

	@Modify(name = "reloadResourcePack", desc = "(Lnet/minecraft/client/resources/IResourcePack;)V")
	fun reloadResourcePack(method: MethodNode) = pulseLoops(method)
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


private fun MethodInsnNode.matches(mappings: RuntimeMappings, owner: String, name: String, descriptor: String) =
	this.owner == mappings[owner] && this.name == mappings.method(owner, name, descriptor) &&
		desc == mappings.descriptor(descriptor)

private fun pulseLoops(method: MethodNode) {
	if (method.instructions.any { it is MethodInsnNode && it.owner == SPLASH }) return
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
