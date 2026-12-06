package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.minecraft189.transform.ClientLifecycleTransformer
import java.io.File
import java.net.URLClassLoader
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.Type

class InventoryUseHookTest {
	@Test
	fun actualRightClickMethodRecordsUseBeforeAnyVanillaInstruction() {
		val type = ClassNode()
		JarFile(System.getProperty("artemis.clientJar")).use { jar ->
			jar.getInputStream(jar.getJarEntry("ave.class")).use {
				ClassReader(it).accept(type, 0)
			}
		}
		val method = type.methods.single { it.name == "ax" && it.desc == "()V" }
		val originalFirst = method.instructions.first
		ClientLifecycleTransformer.transformRightClickMouse(method)
		val hook = method.instructions.first as MethodInsnNode
		assertEquals("onUse", hook.name)
		assertEquals("()V", hook.desc)
		assertEquals(
			Type.getInternalName(ClientLifecycleTransformer::class.java),
			hook.owner,
		)
		assertSame(originalFirst, hook.next)
	}

	@Test
	fun nativePlatformConstructionDoesNotResolveMinecraftInventoryClasses() {
		assertTrue(Minecraft189Platform().transformers.isNotEmpty())
	}

	@Test
	fun shippedPlatformConstructionDoesNotRequireMinecraftOrUnrelocatedKotlin() {
		val artifact = File(System.getProperty("artemis.agentJar")).toURI().toURL()
		URLClassLoader(arrayOf(artifact), ClassLoader.getSystemClassLoader().parent).use { loader ->
			val platform = loader.loadClass(Minecraft189Platform::class.java.name)
			val instance = platform.getConstructor().newInstance()
			val transformers = platform.getMethod("getTransformers").invoke(instance) as List<*>
			assertTrue(transformers.any { it!!.javaClass.simpleName == "ContainerScreenTransformer" })
		}
	}
}
