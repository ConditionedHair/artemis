package com.github.conditioner.artemis.platform.minecraft189

import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode

/** The renderer must establish vanilla tinted-item lighting before its local item transform. */
class ItemLightingTest {
	@Test
	fun tintedItemsUseScopedGuiLightingBeforeLocalTransforms() {
		val type = bytecode("Minecraft189Renderer")
		val method = type.methods.single { it.name == "drawItem" && it.desc.endsWith("ZLjava/lang/String;)V") }
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val lighting = calls.indexOfFirst { it.owner.endsWith("/Minecraft189ItemLighting") && it.name == "<init>" }
		val translate = calls.indexOfFirst { it.name == "translate" }
		val draw = calls.indexOfFirst { it.name == "renderItemAndEffectIntoGUI" }
		assertTrue("Tinted 3D items need scoped GUI lighting, not inherited disabled color material", lighting >= 0)
		assertTrue(lighting < translate && translate < draw)
		assertTrue(calls.drop(draw + 1).any { it.name == "closeFinally" || it.name == "close" })
	}

	@Test
	fun guiLightingPreservesNativeParametersAndRestoresMinecraftCachesBeforePop() {
		val type = bytecode("Minecraft189ItemLighting")
		val setup = type.methods.single { it.name == "<init>" }.instructions.toArray().filterIsInstance<MethodInsnNode>()
		assertTrue(setup.any { it.name == "enableGUIStandardItemLighting" })
		assertTrue(setup.indexOfFirst { it.name == "glPushAttrib" } < setup.indexOfFirst { it.name == "enableGUIStandardItemLighting" })
		val close = type.methods.single { it.name == "close" }.instructions.toArray().filterIsInstance<MethodInsnNode>()
		assertEquals("glPopAttrib", close.last().name)
		for (name in listOf("enableLighting", "disableLighting", "enableLight", "disableLight", "enableColorMaterial", "disableColorMaterial", "colorMaterial", "shadeModel", "resetColor", "color")) {
			assertTrue("Restore cache-aware $name before native parameters", close.any { it.name == name && it.owner.endsWith("/GlStateManager") })
		}
	}

	private fun bytecode(name: String): ClassNode {
		val type = ClassNode()
		javaClass.classLoader.getResourceAsStream("com/github/conditioner/artemis/platform/minecraft189/$name.class")!!.use { ClassReader(it).accept(type, 0) }
		return type
	}
}
