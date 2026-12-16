package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode

/** Mojang names used by the injectors, resolved to the obfuscated runtime names PatchClient rewrites. */
internal val hookSymbols by lazy { RuntimeMappings.forHooks("/mappings/12110-hooks.srg") }

/** Every 1.21.10 injector, applied in this order. */
internal val injectors: List<Injector> by lazy {
	listOf(
		MinecraftInjector,
		GameRendererInjector,
		KeyboardHandlerInjector,
		AbstractContainerScreenInjector,
		MouseHandlerInjector,
		LivingEntityInjector,
		MultiPlayerGameModeInjector,
		KeyboardInputInjector,
		ChatComponentInjector,
		LivingEntityRendererInjector,
		EntityRendererInjector,
		InventoryScreenInjector,
		NameTagStorageInjector,
		NameTagFeatureRendererInjector,
	)
}

/** A call to one of this injector's own `@JvmStatic` callbacks. */
internal fun Injector.callback(name: String, desc: String) =
	MethodInsnNode(INVOKESTATIC, Type.getInternalName(javaClass), name, desc, false)
