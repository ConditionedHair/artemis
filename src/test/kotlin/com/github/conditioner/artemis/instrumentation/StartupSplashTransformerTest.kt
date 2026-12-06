package com.github.conditioner.artemis.instrumentation

import com.github.conditioner.artemis.agent.StartupSplashTransformer
import java.io.File
import java.lang.instrument.ClassFileTransformer
import java.net.URLClassLoader
import java.security.CodeSource
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FrameNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier
import org.objectweb.asm.util.Textifier
import org.objectweb.asm.util.TraceMethodVisitor

class StartupSplashTransformerTest {
	@Test
	fun actualNamedAndProductionClientKeepVanillaCodeFramesAndSchema() {
		val transformer = StartupSplashTransformer()
		for (obfuscated in listOf(false, true)) {
			val source = client(obfuscated)
			JarFile(source).use { jar ->
				val transformed = linkedMapOf<String, ByteArray>()
				for (target in targets(obfuscated)) {
					val original = jar.getInputStream(jar.getJarEntry("$target.class")).use { it.readBytes() }
					val patched = transformer.transform(null, target, null, null, original)!!
					assertArrayEquals(patched, transformer.transform(null, target, null, null, original))
					assertNull(transformer.transform(null, target, null, null, patched))
					val before = node(original)
					val after = node(patched)
					assertEquals(before.fields.map { it.name + it.desc }, after.fields.map { it.name + it.desc })
					assertEquals(before.methods.map { it.name + it.desc }, after.methods.map { it.name + it.desc })
					for ((old, method) in before.methods.zip(after.methods)) {
						Analyzer(BasicVerifier()).analyze(after.name, method)
						if (splashMethod(method, obfuscated)) continue
						assertEquals("$target.${method.name} frames", frames(old), frames(method))
						val stripped = node(patched).methods.single { it.name == method.name && it.desc == method.desc }
						stripHooks(stripped)
						stripped.maxStack = old.maxStack
						assertEquals("$target.${method.name} vanilla code", text(old), text(stripped))
					}
					transformed[target] = patched
				}
				// Linking checks the JVM's stack-map verifier without initialising game classes or GL.
				val libraries = System.getProperty("artemis.gameLibraries").split(File.pathSeparator).map { File(it).toURI().toURL() }
				val urls = (listOf(source.toURI().toURL()) + libraries).toTypedArray()
				val loader = object : URLClassLoader(urls, javaClass.classLoader) {
					override fun loadClass(name: String, resolve: Boolean): Class<*> {
						val bytes = transformed[name.replace('.', '/')]
						if (bytes == null) return super.loadClass(name, resolve)
						val loaded = findLoadedClass(name)
						if (loaded != null) return loaded
						val entry = jar.getJarEntry(name.replace('.', '/') + ".class")
						jar.getInputStream(entry).use { it.readBytes() }
						return defineClass(name, bytes, 0, bytes.size, CodeSource(source.toURI().toURL(), entry.certificates))
					}
				}
				loader.use {
					for (target in transformed.keys) Class.forName(target.replace('/', '.'), false, it).declaredMethods
				}
			}
		}
	}

	@Test
	fun actualStartupHooksFollowDisplayModelsInterfaceAndBothMenuBranches() {
		for (obfuscated in listOf(false, true)) {
			val minecraft = patchedMinecraft(obfuscated)
			val startup = minecraft.methods.single { it.name == if (obfuscated) "am" else "startGame" }
			val instructions = startup.instructions.toArray().filter { it.opcode >= 0 }
			val stages = instructions.filterIsInstance<MethodInsnNode>().filter { it.owner == SPLASH && it.name == "stage" }
			assertEquals(listOf(0, 2, 3, 4, 4), stages.map { it.previous.opcode - Opcodes.ICONST_0 })
			val start = instructions.indexOf(stages.first())
			assertEquals(if (obfuscated) "ap" else "createDisplay", (instructions[start - 2] as MethodInsnNode).name)
			val textures = instructions.indexOf(stages[1])
			assertEquals(if (obfuscated) "bmh" else "net/minecraft/client/renderer/texture/TextureMap", (instructions[textures + 1] as TypeInsnNode).desc)
			val models = instructions.indexOf(stages[2])
			assertEquals(if (obfuscated) "a" else "registerReloadListener", (instructions[models - 2] as MethodInsnNode).name)
			assertEquals(if (obfuscated) "aP" else "modelManager", (instructions[models - 3] as FieldInsnNode).name)
			for (stage in stages.drop(3)) {
				val menu = instructions[instructions.indexOf(stage) + 1] as MethodInsnNode
				assertEquals(if (obfuscated) "a" else "displayGuiScreen", menu.name)
				assertEquals(if (obfuscated) "(Laxu;)V" else "(Lnet/minecraft/client/gui/GuiScreen;)V", menu.desc)
			}
			for (instruction in startup.instructions) {
				if (instruction.opcode == Opcodes.RETURN) assertEquals("finish", (instruction.previous as MethodInsnNode).name)
			}
			val splash = minecraft.methods.single { splashMethod(it, obfuscated) }
			assertEquals(listOf(Opcodes.ICONST_1, Opcodes.INVOKESTATIC, Opcodes.RETURN), splash.instructions.map { it.opcode })
			assertEquals(listOf("stage"), calls(splash).map { it.name })
			for (method in minecraft.methods.filter { it !== startup && it !== splash }) assertTrue(calls(method).isEmpty())
		}
	}

	@Test
	fun resourceModelAndTextureLoopsPulseWithoutReactivatingLaterReloads() {
		for (obfuscated in listOf(false, true)) {
			JarFile(client(obfuscated)).use { jar ->
				for (target in targets(obfuscated).drop(1)) {
					val original = jar.getInputStream(jar.getJarEntry("$target.class")).use { it.readBytes() }
					val changed = StartupSplashTransformer().transform(null, target, null, null, original)!!
					val methods = node(changed).methods
					assertTrue("$target loop and entry pulses", methods.sumOf { calls(it).size } > 3)
					for (method in methods) {
						assertTrue(calls(method).all { it.name == "pulse" && it.desc == "()V" })
						if (method.name.startsWith("<") || method.name in listOf("updateAnimations", "tick", "d", "e") && target in listOf("bmh", "net/minecraft/client/renderer/texture/TextureMap")) assertTrue(calls(method).isEmpty())
					}
				}
			}
		}
	}

	@Test
	fun finishCoversEveryNormalReturnButNotThrowsOrOtherMethods() {
		val writer = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)
		writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "ave", null, "java/lang/Object", null)
		for (name in listOf("am", "other")) {
			val method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "()V", null, null)
			val alternate = org.objectweb.asm.Label()
			val failure = org.objectweb.asm.Label()
			method.visitCode()
			method.visitInsn(Opcodes.ICONST_0)
			method.visitJumpInsn(Opcodes.IFEQ, alternate)
			method.visitInsn(Opcodes.RETURN)
			method.visitLabel(alternate)
			method.visitInsn(Opcodes.ICONST_0)
			method.visitJumpInsn(Opcodes.IFEQ, failure)
			method.visitInsn(Opcodes.RETURN)
			method.visitLabel(failure)
			method.visitInsn(Opcodes.ACONST_NULL)
			method.visitInsn(Opcodes.ATHROW)
			method.visitMaxs(0, 0)
			method.visitEnd()
		}
		writer.visitEnd()
		val changed = StartupSplashTransformer().transform(null, "ave", null, null, writer.toByteArray())!!
		val methods = node(changed).methods
		assertEquals(listOf("finish", "finish"), calls(methods[0]).map { it.name })
		assertTrue(calls(methods[1]).isEmpty())
		assertEquals(Opcodes.ACONST_NULL, methods[0].instructions.last.previous.opcode)
		for (method in methods) Analyzer(BasicVerifier()).analyze("ave", method)
	}

	@Test
	fun eachClassSelectsItsOwnNamespaceAndMatchesTheFullSplashDescriptor() {
		val transformer = StartupSplashTransformer()
		val named = Triple("net/minecraft/client/Minecraft", "drawSplashScreen", "(Lnet/minecraft/client/renderer/texture/TextureManager;)V")
		val production = Triple("ave", "a", "(Lbmj;)V")
		for ((owner, name, descriptor) in listOf(production, named, production, named)) {
			val writer = ClassWriter(0)
			writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null)
			for (desc in listOf(descriptor, "(Ljava/lang/Object;)V")) {
				val method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, desc, null, null)
				method.visitCode()
				method.visitInsn(Opcodes.RETURN)
				method.visitMaxs(0, 2)
				method.visitEnd()
			}
			writer.visitEnd()
			val patched = transformer.transform(null, owner, null, null, writer.toByteArray())!!
			val methods = node(patched).methods
			assertEquals(listOf("stage"), calls(methods.single { it.desc == descriptor }).map { it.name })
			assertTrue(calls(methods.single { it.desc == "(Ljava/lang/Object;)V" }).isEmpty())
			assertNull(transformer.transform(null, owner, null, null, patched))
		}
	}

	@Test
	fun unrelatedClassesAreNotParsedAndUnrelatedOverloadsAreUnchanged() {
		val transformer = StartupSplashTransformer()
		for (name in listOf(null, "other/ave", "net/minecraft/client/gui/GuiMainMenu", "net/minecraft/unknown/Class")) assertNull(transformer.transform(null, name, null, null, byteArrayOf(1)))
		val writer = ClassWriter(0)
		writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "ave", null, "java/lang/Object", null)
		val method = writer.visitMethod(Opcodes.ACC_PUBLIC, "am", "(I)V", null, null)
		method.visitCode()
		method.visitInsn(Opcodes.RETURN)
		method.visitMaxs(0, 2)
		method.visitEnd()
		writer.visitEnd()
		assertNull(transformer.transform(null, "ave", null, null, writer.toByteArray()))
	}

	@Test
	fun shippedTransformerAndPremainRetainEarlyProductionHooks() {
		val artifact = File(System.getProperty("artemis.agentJar"))
		URLClassLoader(arrayOf(artifact.toURI().toURL()), null).use { loader ->
			val transformer = loader.loadClass(StartupSplashTransformer::class.java.name).getConstructor().newInstance() as ClassFileTransformer
			JarFile(client(true)).use { jar ->
				for (target in targets(true)) {
					val original = jar.getInputStream(jar.getJarEntry("$target.class")).use { it.readBytes() }
					val changed = transformer.transform(null, target, null, null, original)!!
					val result = node(changed)
					assertTrue(result.methods.any { calls(it).isNotEmpty() })
					for (method in result.methods) Analyzer(BasicVerifier()).analyze(target, method)
				}
			}
			JarFile(artifact).use { jar ->
				val agent = node(jar.getInputStream(jar.getJarEntry("com/github/conditioner/artemis/agent/ArtemisAgent.class")).use { it.readBytes() })
				val premain = agent.methods.single { it.name == "premain" }
				val calls = premain.instructions.filterIsInstance<MethodInsnNode>()
				val create = calls.indexOfFirst { it.owner == "com/github/conditioner/artemis/agent/StartupSplashTransformer" && it.name == "<init>" }
				assertTrue(create >= 0)
				assertEquals("addTransformer", calls[create + 1].name)
				assertTrue(create < calls.indexOfFirst { it.owner == "java/lang/Thread" && it.name == "start" })
				val renderer = node(jar.getInputStream(jar.getJarEntry("$SPLASH.class")).use { it.readBytes() })
				for ((name, desc) in listOf("stage" to "(I)V", "pulse" to "()V", "finish" to "()V")) assertTrue(renderer.methods.any { it.name == name && it.desc == desc && it.access and Opcodes.ACC_STATIC != 0 })
			}
		}
	}

	private fun patchedMinecraft(obfuscated: Boolean): ClassNode =
		JarFile(client(obfuscated)).use { jar ->
			val name = targets(obfuscated).first()
			val bytes = jar.getInputStream(jar.getJarEntry("$name.class")).use { it.readBytes() }
			node(StartupSplashTransformer().transform(null, name, null, null, bytes)!!)
		}

	private fun client(obfuscated: Boolean): File {
		val original = File(System.getProperty("artemis.clientJar"))
		return if (obfuscated) original else File(original.parentFile, "client-1.8.9-mcp.jar")
	}

	private fun targets(obfuscated: Boolean) =
		if (obfuscated) listOf("ave", "bmh", "bot", "bnn")
		else listOf("net/minecraft/client/Minecraft", "net/minecraft/client/renderer/texture/TextureMap", "net/minecraft/client/resources/model/ModelBakery", "net/minecraft/client/resources/SimpleReloadableResourceManager")

	private fun node(bytes: ByteArray) = ClassNode().also { ClassReader(bytes).accept(it, 0) }

	private fun calls(method: MethodNode) = method.instructions.filterIsInstance<MethodInsnNode>().filter { it.owner == SPLASH }

	private fun splashMethod(method: MethodNode, obfuscated: Boolean) = method.name == (if (obfuscated) "a" else "drawSplashScreen") && method.desc == (if (obfuscated) "(Lbmj;)V" else "(Lnet/minecraft/client/renderer/texture/TextureManager;)V")

	private fun frames(method: MethodNode) = method.instructions.filterIsInstance<FrameNode>().map { listOf(it.type, it.local?.map { value -> if (value is org.objectweb.asm.tree.LabelNode) "label" else value }, it.stack?.map { value -> if (value is org.objectweb.asm.tree.LabelNode) "label" else value }) }

	private fun stripHooks(method: MethodNode) {
		for (call in calls(method)) {
			if (call.name == "stage") method.instructions.remove(call.previous)
			method.instructions.remove(call)
		}
	}

	private fun text(method: MethodNode): String {
		val printer = Textifier()
		method.accept(TraceMethodVisitor(printer))
		return printer.text.toString()
	}

	private companion object {
		const val SPLASH = "com/github/conditioner/artemis/loading/StartupSplash"
	}
}
