package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.platform.minecraft189.transform.MainMenuTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeBackgroundTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.VanillaButtonTransformer
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuLayout
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.URLClassLoader
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier
import org.objectweb.asm.util.Textifier
import org.objectweb.asm.util.TraceMethodVisitor

class NativeMenuTransformersTest {
	private val hooks = "com/github/conditioner/artemis/platform/minecraft189/ui/NativeMenuHooks"

	@Test
	fun readableMappingsPatchActualNamedMenusAndButtons() {
		JarFile(System.getProperty("artemis.namedClientJar")).use { jar ->
			fun namedClass(name: String) = ClassNode().also { type ->
				jar.getInputStream(jar.getJarEntry("net/minecraft/client/gui/$name.class")).use { ClassReader(it).accept(type, 0) }
			}
			val menu = namedClass("GuiMainMenu")
			MainMenuTransformer.initGui(menu.methods.single { it.name == "initGui" && it.desc == "()V" })
			MainMenuTransformer.drawScreen(menu.methods.single { it.name == "drawScreen" && it.desc == "(IIF)V" })
			verify(menu)
			val button = namedClass("GuiButton")
			VanillaButtonTransformer.drawButton(button.methods.single { it.name == "drawButton" && it.desc == "(Lnet/minecraft/client/Minecraft;II)V" })
			VanillaButtonTransformer.setWidth(button.methods.single { it.name == "setWidth" && it.desc == "(I)V" })
			verify(button)
			val screen = namedClass("GuiScreen")
			NativeBackgroundTransformer.drawBackground(screen.methods.single { it.name == "drawBackground" && it.desc == "(I)V" })
			verify(screen)
			assertTrue(menu.methods.flatMap { it.instructions.toArray().toList() }.filterIsInstance<MethodInsnNode>().any { it.owner == hooks && it.name == "drawMainMenu" })
		}
	}

	@Test
	fun partialMappingsMayRenameOwnersWithoutRenamingMembers() {
		val mappings = Mappings(("aya: net/minecraft/client/gui/GuiMainMenu\n" +
			"avs: net/minecraft/client/gui/GuiButton\n" +
			"axu: net/minecraft/client/gui/GuiScreen\n" +
			"ave: net/minecraft/client/Minecraft\n").byteInputStream())
		val menu = gameClass("aya")
		val button = gameClass("avs")
		val screen = gameClass("axu")
		for (type in listOf(menu, button, screen)) Transformer(null).applyMappings(type, mappings)
		patchMenu(menu)
		VanillaButtonTransformer.drawButton(button.methods.single { it.name == "a" && it.desc == "(Lnet/minecraft/client/Minecraft;II)V" })
		val resize = button.methods.single { it.name == "a" && it.desc == "(I)V" }
		VanillaButtonTransformer.setWidth(resize)
		assertTrue(resize.instructions.toArray().filterIsInstance<FieldInsnNode>().any { it.opcode == Opcodes.PUTFIELD && it.name == "g" })
		NativeBackgroundTransformer.drawBackground(screen.methods.single { it.name == "c" && it.desc == "(I)V" })
		for (type in listOf(menu, button, screen)) verify(type)
	}

	@Test
	fun replacesOnlyDirtBackgroundAndRetainsInWorldDimming() {
		val type = gameClass("axu")
		val background = type.methods.single { it.name == "c" && it.desc == "(I)V" }
		val untouched = type.methods.filterNot { it === background }.associate { it.name + it.desc to text(it) }
		NativeBackgroundTransformer.drawBackground(background)
		val calls = background.instructions.toArray().filterIsInstance<MethodInsnNode>()
		assertEquals(1, calls.size)
		assertEquals("com/github/conditioner/artemis/platform/minecraft189/ui/NativeScreenBackground", calls.single().owner)
		assertEquals("(II)V", calls.single().desc)
		for ((signature, before) in untouched) assertEquals(signature, before, text(type.methods.single { it.name + it.desc == signature }))
		verify(type)
	}

	@Test
	fun replacesOnlyMainMenuArtAndRetainsNativeButtonsWarningsAndRealms() {
		val type = gameClass("aya")
		val untouched = type.methods.filterNot { it.name == "b" && it.desc == "()V" || it.name == "a" && it.desc == "(IIF)V" }.associate { it.name + it.desc to text(it) }
		patchMenu(type)
		val draw = type.methods.single { it.name == "a" && it.desc == "(IIF)V" }
		val calls = draw.instructions.toArray().filterIsInstance<MethodInsnNode>()
		assertEquals(1, calls.count { it.owner == hooks && it.name == "drawMainMenu" })
		assertFalse(calls.any { it.owner == "aya" && it.name == "c" && it.desc == "(IIF)V" })
		assertTrue(calls.any { it.owner == "axu" && it.name == "a" && it.desc == "(IIF)V" && it.opcode == Opcodes.INVOKESPECIAL })
		assertTrue(calls.any { it.owner == "aya" && it.name == "a" && it.desc == "()Z" })
		assertTrue(draw.instructions.toArray().filterIsInstance<FieldInsnNode>().any { it.name == "x" && it.desc == "Ljava/lang/String;" })
		for ((signature, before) in untouched) assertEquals(signature, before, text(type.methods.single { it.name + it.desc == signature }))
		verify(type)
	}

	@Test
	fun laysOutAfterDemoAndNormalButtonCreationBeforeWarningBounds() {
		val type = gameClass("aya")
		patchMenu(type)
		val init = type.methods.single { it.name == "b" && it.desc == "()V" }
		val instructions = init.instructions.toArray().toList()
		val layout = instructions.filterIsInstance<MethodInsnNode>().single { it.owner == hooks && it.name == "layout" }
		val constructors = instructions.filterIsInstance<MethodInsnNode>().filter { it.name == "<init>" && it.owner in listOf("avs", "avz") }
		assertTrue(constructors.isNotEmpty())
		assertTrue(constructors.all { instructions.indexOf(it) < instructions.indexOf(layout) })
		assertTrue(instructions.indexOf(layout) < instructions.indexOfFirst { it.opcode == Opcodes.MONITORENTER })
		// Demo/normal selection and native Realms setup remain intact.
		assertEquals(text(gameClass("aya").methods.single { it.name == "b" && it.desc == "(II)V" }), text(type.methods.single { it.name == "b" && it.desc == "(II)V" }))
	}

	@Test
	fun buttonHookPreservesVisibilityHoverAndTheSpecialisedDragFallback() {
		val type = gameClass("avs")
		val draw = type.methods.single { it.name == "a" && it.desc == "(Lave;II)V" }
		val untouched = type.methods.filterNot { it === draw }.associate { it.name + it.desc to text(it) }
		VanillaButtonTransformer.drawButton(draw)
		val instructions = draw.instructions.toArray().toList()
		val hook = instructions.filterIsInstance<MethodInsnNode>().single { it.owner == "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks" && it.name == "drawButton" }
		assertEquals("(Lavs;IIZ)Z", hook.desc)
		assertTrue(instructions.indexOfFirst { it is FieldInsnNode && it.name == "n" && it.opcode == Opcodes.PUTFIELD } < instructions.indexOf(hook))
		assertTrue(instructions.indexOfFirst { it.opcode == Opcodes.RETURN } < instructions.indexOf(hook)) // Hidden buttons return first.
		val drags = instructions.filterIsInstance<MethodInsnNode>().filter { it.owner == "avs" && it.name == "b" && it.desc == "(Lave;II)V" }
		assertEquals(2, drags.size) // One native dispatch on each exclusive themed/fallback path.
		assertTrue(instructions.indexOf(drags.first()) < instructions.indexOf(hook))
		assertTrue(instructions.indexOf(drags.last()) > instructions.indexOf(hook))
		for ((signature, before) in untouched) assertEquals(signature, before, text(type.methods.single { it.name + it.desc == signature }))
		verify(type)
	}

	@Test
	fun patchedRealClientClassesPassJvmStackMapVerificationWithoutInitialisingMinecraft() {
		val patched = listOf("aya", "avs").associateWith { name ->
			val type = gameClass(name)
			if (name == "aya") {
				patchMenu(type)
			} else {
				VanillaButtonTransformer.drawButton(type.methods.single { it.name == "a" && it.desc == "(Lave;II)V" })
				VanillaButtonTransformer.setWidth(type.methods.single { it.name == "a" && it.desc == "(I)V" })
			}
			bytes(type)
		}
		val urls = (listOf(System.getProperty("artemis.agentJar"), System.getProperty("artemis.clientJar")) + System.getProperty("artemis.gameLibraries", "").split(File.pathSeparator)).filter { it.isNotEmpty() }.map { File(it).toURI().toURL() }
		object : URLClassLoader(urls.toTypedArray(), null) {
			override fun findClass(name: String): Class<*> {
				// Define all obfuscated root-package classes unsigned, as LaunchWrapper does,
				// rather than mixing patched bytes with the official JAR's signer domain.
				val content = patched[name] ?: if ('.' !in name) getResourceAsStream("$name.class")?.use { it.readBytes() } else null
				return content?.let { defineClass(name, it, 0, it.size) } ?: super.findClass(name)
			}
		}.use { loader ->
			for (name in listOf("avs", "aya")) {
				val type = Class.forName(name, false, loader)
				assertSame(loader, type.classLoader)
				assertTrue(type.declaredMethods.isNotEmpty())
			}
			val buttonType = loader.loadClass("avs")
			val constructor = buttonType.getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
			val ids = listOf(1, 2, 14, 0, 4, 5)
			val buttons = ids.map { constructor.newInstance(it, 0, 0, "Button") }
			buttonType.getField("l").setBoolean(buttons[3], false)
			val height = buttonType.getDeclaredField("g").apply { isAccessible = true }
			val width = buttonType.getDeclaredField("f").apply { isAccessible = true }
			val setWidth = buttonType.getMethod("a", Int::class.javaPrimitiveType)
			setWidth.invoke(buttons.first(), 120)
			assertEquals(20, height.getInt(buttons.first())) // Ordinary menus retain their height.
			val runtimeHooks = loader.loadClass(hooks.replace('/', '.'))
			val layout = runtimeHooks.getMethod("layout", List::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
			for ((viewportWidth, viewportHeight) in listOf(80 to 60, 427 to 240)) {
				layout.invoke(null, buttons, viewportWidth, viewportHeight)
				for (placement in NativeMenuLayout.arrange(viewportWidth, viewportHeight, ids).buttons) {
					val button = buttons[placement.index]
					assertEquals(ids[placement.index], buttonType.getField("k").getInt(button))
					assertEquals(ids[placement.index] != 0, buttonType.getField("l").getBoolean(button))
					assertEquals(ids[placement.index] in listOf(0, 5, 4), button.javaClass.simpleName == "NativeMenuIconButton")
					assertEquals(placement.width, width.getInt(buttons[placement.index]))
					assertEquals(placement.height, height.getInt(buttons[placement.index]))
					assertEquals(placement.x, buttonType.getField("h").getInt(buttons[placement.index]))
					assertEquals(placement.y, buttonType.getField("i").getInt(buttons[placement.index]))
				}
			}
			assertEquals(20, runtimeHooks.getMethod("resizeHeight", Int::class.javaPrimitiveType).invoke(null, 20))
			val language = loader.loadClass("avz").getConstructor(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType).newInstance(5, 0, 0)
			assertEquals(false, loader.loadClass("com.github.conditioner.artemis.platform.minecraft189.ui.NativeControlHooks").getMethod("drawButton", buttonType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType).invoke(null, language, 20, 20, true))
		}
	}

	private fun gameClass(name: String) = JarFile(System.getProperty("artemis.clientJar")).use { jar ->
		ClassNode().also { type -> jar.getInputStream(jar.getJarEntry("$name.class")).use { ClassReader(it).accept(type, 0) } }
	}

	private fun patchMenu(type: ClassNode) {
		MainMenuTransformer.initGui(type.methods.single { it.name == "b" && it.desc == "()V" })
		MainMenuTransformer.drawScreen(type.methods.single { it.name == "a" && it.desc == "(IIF)V" })
	}

	private fun bytes(type: ClassNode): ByteArray = ClassWriter(ClassWriter.COMPUTE_MAXS).also { type.accept(it) }.toByteArray()

	private fun verify(type: ClassNode) {
		val checked = ClassNode().also { ClassReader(bytes(type)).accept(it, 0) }
		for (method in checked.methods) Analyzer(BasicVerifier()).analyze(checked.name, method)
	}

	private fun text(method: MethodNode): String {
		val printer = Textifier()
		method.accept(TraceMethodVisitor(printer))
		return StringWriter().also { printer.print(PrintWriter(it)) }.toString()
	}
}
