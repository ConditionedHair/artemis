package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeOptionSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativePageSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeSliderPaintingTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeVolumeSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.OptiFineShaderSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.VanillaButtonTransformer
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.reflect.Proxy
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

class NativeControlTransformersTest {
	private val hooks = "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks"
	private val optifineJar = File(".cache/optifine/OptiFine-1.8.9.jar")
	private val sliders = available(listOf("awj", "avx", "axz\$a", "net/optifine/shaders/gui/GuiSliderShaderOption"))

	private fun available(names: List<String>) = names.filter { !it.startsWith("net/optifine/") || optifineJar.isFile }

	@Test
	fun suppressesOnlySliderPaintingAfterTheLastNativeCaptionUpdate() {
		for (name in sliders) {
			val type = gameClass(name)
			val drag = type.methods.single { it.name == "b" && it.desc == "(Lave;II)V" }
			val before = text(drag)
			val untouched = type.methods.filterNot { it === drag }.associate { it.name + it.desc to text(it) }
			NativeSliderPaintingTransformer().mouseDragged(drag)
			val instructions = drag.instructions.toArray().toList()
			val hook = instructions.filterIsInstance<MethodInsnNode>().single { it.owner == hooks }
			val caption = instructions.filterIsInstance<FieldInsnNode>().last { it.opcode == Opcodes.PUTFIELD && it.name == "j" }
			assertTrue(name, instructions.indexOf(caption) < instructions.indexOf(hook))
			assertEquals(before.substringBeforeLast("PUTFIELD"), text(drag).substringBeforeLast("PUTFIELD"))
			for ((signature, original) in untouched) assertEquals("$name $signature", original, text(type.methods.single { it.name + it.desc == signature }))
			verify(type)
		}
	}

	@Test
	fun readableMappingsPatchActualNamedSliders() {
		JarFile(System.getProperty("artemis.namedClientJar")).use { jar ->
			for (name in listOf("net/minecraft/client/gui/GuiOptionSlider", "net/minecraft/client/gui/GuiSlider", "net/minecraft/client/gui/GuiScreenOptionsSounds\$Button")) {
				val type = ClassNode().also { node -> jar.getInputStream(jar.getJarEntry("$name.class")).use { ClassReader(it).accept(node, 0) } }
				val drag = type.methods.single { it.name == "mouseDragged" && it.desc == "(Lnet/minecraft/client/Minecraft;II)V" }
				NativeSliderPaintingTransformer().mouseDragged(drag)
				val hook = drag.instructions.toArray().filterIsInstance<MethodInsnNode>().single { it.owner == hooks }
				assertEquals("(Lnet/minecraft/client/gui/GuiButton;)Z", hook.desc)
				verify(type)
			}
		}
	}

	@Test
	fun registrationsDiscoverTheInheritedPatchForEverySliderTarget() {
		val registrations = listOf(NativeOptionSliderTransformer(), NativePageSliderTransformer(), NativeVolumeSliderTransformer(), OptiFineShaderSliderTransformer())
		for (registration in registrations) Transformer.addTransformer(registration)
		try {
			for (name in sliders) {
				val original = bytes(gameClass(name))
				val patched = Transformer(null).transform(null, name, null, null, original)
				val type = ClassNode().also { ClassReader(patched).accept(it, 0) }
				assertTrue(name, type.methods.flatMap { it.instructions.toArray().toList() }.filterIsInstance<MethodInsnNode>().any { it.owner == hooks && it.name == "isSupported" })
			}
		} finally {
			for (registration in registrations) Transformer.removeTransformer(registration)
		}
	}

	@Test
	fun namedOptiFineRegistrationWorksWithoutAnExternalOwnerMapping() {
		org.junit.Assume.assumeTrue("Requires locally supplied OptiFine", optifineJar.isFile)
		val name = "net/optifine/shaders/gui/GuiSliderShaderOption"
		val mappings = Mappings("ave: net/minecraft/client/Minecraft\nbmj: net/minecraft/client/renderer/texture/TextureManager\nbfl: net/minecraft/client/renderer/GlStateManager\navs: net/minecraft/client/gui/GuiButton\n".byteInputStream())
		val type = gameClass(name)
		type.methods.single { it.name == "b" && it.desc == "(Lave;II)V" }.name = "mouseDragged"
		Transformer(null).applyMappings(type, mappings)
		assertNull(mappings.getClassMappingFromObf(name))
		val registration = OptiFineShaderSliderTransformer()
		Transformer.addTransformer(registration)
		try {
			val patched = Transformer(mappings).transform(null, name, null, null, bytes(type))
			val result = ClassNode().also { ClassReader(patched).accept(it, 0) }
			val method = result.methods.single { it.name == "mouseDragged" }
			assertEquals(1, method.instructions.toArray().filterIsInstance<MethodInsnNode>().count { it.owner == hooks && it.name == "isSupported" })
			// A mapping with inherited method information must not inject a second guard.
			registration.mouseDragged(method)
			assertEquals(1, method.instructions.toArray().filterIsInstance<MethodInsnNode>().count { it.owner == hooks && it.name == "isSupported" })
		} finally {
			Transformer.removeTransformer(registration)
		}
	}

	@Test
	fun realClientClassesVerifyAndKnownNativeSubclassesAreAcceptedWithoutInitialisingTheRenderer() {
		loader().use { loader ->
			val button = loader.loadClass("avs")
			val supports = loader.loadClass(hooks.replace('/', '.')).getMethod("isSupported", button)
			val unsafeClass = Class.forName("sun.misc.Unsafe")
			val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
			val allocate = unsafeClass.getMethod("allocateInstance", Class::class.java)
			val known = sliders + listOf("avs", "awe", "awb", "axx\$a", "axn\$1", "net/optifine/gui/GuiButtonOF", "net/optifine/gui/GuiOptionButtonOF", "net/optifine/gui/GuiOptionSliderOF", "net/optifine/shaders/gui/GuiButtonShaderOption", "net/optifine/shaders/gui/GuiButtonEnumShaderOption")
			for (name in available(known)) {
				val type = Class.forName(name.replace('/', '.'), false, loader)
				assertTrue(type.declaredMethods.isNotEmpty() || type.declaredConstructors.isNotEmpty())
				assertEquals(name, true, supports.invoke(null, allocate.invoke(unsafe, type)))
			}
			for (name in available(listOf("avz", "awc", "awp", "ayo\$a", "azd\$a", "net/optifine/shaders/gui/GuiButtonDownloadShaders"))) {
				assertEquals(name, false, supports.invoke(null, allocate.invoke(unsafe, loader.loadClass(name.replace('/', '.')))))
			}
		}
	}

	@Test
	fun actualNativePageSliderStillPressesDragsClampsNotifiesAndReleasesAcrossItsOriginalRange() {
		loader().use { loader ->
			val type = loader.loadClass("avx")
			val responderType = loader.loadClass("awg\$b")
			val values = mutableListOf<Float>()
			val responder = Proxy.newProxyInstance(loader, arrayOf(responderType)) { _, method, args ->
				if (method.parameterTypes.contentEquals(arrayOf(Int::class.javaPrimitiveType, Float::class.javaPrimitiveType))) values += args[1] as Float
				null
			}
			val locale = loader.loadClass("bnt").getConstructor().newInstance()
			loader.loadClass("bnq").getDeclaredField("a").apply { isAccessible = true }.set(null, locale)
			val constructor = type.declaredConstructors.single()
			val slider = constructor.newInstance(responder, 7, 10, 20, "test.slider", -10f, 30f, 0f, null)
			val minecraft = loader.loadClass("ave")
			val press = type.getMethod("c", minecraft, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
			val drag = type.getDeclaredMethod("b", minecraft, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType).apply { isAccessible = true }
			val release = type.getMethod("a", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
			val value = type.getMethod("c")
			assertEquals(true, press.invoke(slider, null, 85, 25))
			assertEquals(10f, value.invoke(slider))
			drag.invoke(slider, null, 1000, 25)
			assertEquals(30f, value.invoke(slider))
			drag.invoke(slider, null, -100, 25)
			assertEquals(-10f, value.invoke(slider))
			release.invoke(slider, 1000, 25)
			val count = values.size
			drag.invoke(slider, null, 85, 25)
			assertEquals(-10f, value.invoke(slider))
			assertEquals(count, values.size)
			assertEquals(listOf(10f, 30f, -10f), values)
			loader.loadClass("avs").getField("l").setBoolean(slider, false)
			assertEquals(false, press.invoke(slider, null, 85, 25))
		}
	}

	@Test
	fun superSecretAndSkinAndBindingControlsKeepTheirOriginalActionAndSoundMethods() {
		val secret = gameClass("axn\$1")
		assertEquals("avs", secret.superName)
		assertTrue(secret.methods.any { it.name == "a" && it.desc == "(Lbpz;)V" })
		assertFalse(secret.methods.any { it.name == "a" && it.desc == "(Lave;II)V" })
		assertFalse(gameClass("axx\$a").methods.any { it.name == "a" && it.desc == "(Lave;II)V" })
		val binding = gameClass("ayi\$b")
		assertTrue(binding.methods.flatMap { it.instructions.toArray().toList() }.filterIsInstance<MethodInsnNode>().any { it.owner == "avs" && it.name == "<init>" })
	}

	private fun loader(): URLClassLoader {
		val patched = (sliders + "avs").associate { name ->
			val type = gameClass(name)
			if (name == "avs") VanillaButtonTransformer.drawButton(type.methods.single { it.name == "a" && it.desc == "(Lave;II)V" })
			else NativeSliderPaintingTransformer().mouseDragged(type.methods.single { it.name == "b" && it.desc == "(Lave;II)V" })
			name.replace('/', '.') to bytes(type)
		}
		val paths = listOf(System.getProperty("artemis.agentJar"), System.getProperty("artemis.clientJar"), ".cache/optifine/OptiFine-1.8.9.jar") + System.getProperty("artemis.gameLibraries", "").split(File.pathSeparator)
		return object : URLClassLoader(paths.filter { it.isNotEmpty() }.map { File(it).toURI().toURL() }.toTypedArray(), null) {
			override fun findClass(name: String): Class<*> {
				val content = patched[name] ?: if ('.' !in name) getResourceAsStream("$name.class")?.use { it.readBytes() } else null
				return content?.let { defineClass(name, it, 0, it.size) } ?: super.findClass(name)
			}
		}
	}

	private fun gameClass(name: String): ClassNode = JarFile(if (name.startsWith("net/optifine/")) ".cache/optifine/OptiFine-1.8.9.jar" else System.getProperty("artemis.clientJar")).use { jar ->
		ClassNode().also { type -> jar.getInputStream(jar.getJarEntry("$name.class")).use { ClassReader(it).accept(type, 0) } }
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
