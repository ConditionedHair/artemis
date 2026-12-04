package com.github.conditioner.artemis.platform.minecraft189

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode

class ScreenDepthLayerTest {
	@Test
	fun screenLayersClearDepthWithScopedNativeState() {
		val type = ClassNode()
		javaClass.classLoader.getResourceAsStream("com/github/conditioner/artemis/platform/minecraft189/Minecraft189Renderer.class")!!.use {
			ClassReader(it).accept(type, 0)
		}
		val calls = type.methods.single { it.name == "beginScreenLayer" }.instructions.toArray().filterIsInstance<MethodInsnNode>()
		assertEquals("glPushAttrib", calls.first().name)
		val clear = calls.indexOfFirst { it.name == "glClear" }
		assertTrue(clear > 0)
		for (name in listOf("glDepthMask", "glDisable", "glClearDepth")) {
			assertTrue("Configure unrestricted depth clear: $name", calls.take(clear).any { it.name == name })
		}
		assertTrue(calls.drop(clear + 1).any { it.name == "glPopAttrib" })
		assertTrue("Do not desynchronise Minecraft's cache during the native scope", calls.all { it.owner == "org/lwjgl/opengl/GL11" })
	}
}
