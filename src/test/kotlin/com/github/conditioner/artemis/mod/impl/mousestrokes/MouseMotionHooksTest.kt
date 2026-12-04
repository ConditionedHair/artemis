package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.transform.MouseMotionTransformer
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier

class MouseMotionHooksTest {
	private val owner = "net/minecraft/util/MouseHelper"
	private val input = "com/github/conditioner/artemis/mod/impl/mousestrokes/MouseMotionInput"

	@Test
	fun readableHookPatchesActualObfuscatedAndNamedHelpersWithoutConsumingMoreInput() {
		val obfuscated = RuntimeMappings.obfuscated
		val obfuscatedOwner = obfuscated[owner]
		val obfuscatedMethod = obfuscated.method(owner, "mouseXYChange", "()V")
		val namedMappings = Mappings(("$obfuscatedOwner: $owner\n\t$obfuscatedMethod()V -> mouseXYChange\n").byteInputStream())
		val hook = MouseMotionTransformer()
		Transformer.addTransformer(hook)
		try {
			for (named in listOf(false, true)) {
				val className = if (named) owner else obfuscatedOwner
				val methodName = if (named) "mouseXYChange" else obfuscatedMethod
				val property = if (named) "artemis.namedClientJar" else "artemis.clientJar"
				val original = JarFile(System.getProperty(property)).use { jar ->
					jar.getInputStream(jar.getJarEntry("$className.class")).use { it.readBytes() }
				}
				val before = read(original).methods.single { it.name == methodName && it.desc == "()V" }
				val originalCalls = calls(before).map { it.owner + "." + it.name + it.desc }
				assertEquals(1, originalCalls.count { it == "org/lwjgl/input/Mouse.getDX()I" })
				assertEquals(1, originalCalls.count { it == "org/lwjgl/input/Mouse.getDY()I" })
				val patched = Transformer(if (named) namedMappings else null).transform(null, className, null, null, original)
				val type = read(patched)
				val method = type.methods.single { it.name == methodName && it.desc == "()V" }
				val capture = calls(method).single { it.owner == input }
				assertEquals("capture", capture.name)
				assertEquals("(Ljava/lang/Object;)V", capture.desc)
				assertEquals(Opcodes.INVOKESTATIC, capture.opcode)
				assertEquals(originalCalls, calls(method).filterNot { it.owner == input }.map { it.owner + "." + it.name + it.desc })
				assertEquals(Opcodes.RETURN, capture.next.opcode)
				assertEquals(Opcodes.ALOAD, capture.previous.opcode)
				assertEquals(0, (capture.previous as VarInsnNode).`var`)
				for (target in type.methods) Analyzer(BasicVerifier()).analyze(type.name, target)
			}
		} finally {
			Transformer.removeTransformer(hook)
		}
	}

	@Test
	fun everyNormalReturnReceivesOneCaptureAndOtherInstructionsRemainIntact() {
		val method = MethodNode(Opcodes.ACC_PUBLIC, "mouseXYChange", "()V", null, null)
		val first = InsnNode(Opcodes.RETURN)
		val second = InsnNode(Opcodes.RETURN)
		method.instructions.add(first)
		method.instructions.add(second)
		MouseMotionTransformer.patchMouseXYChange(method)
		assertEquals(2, calls(method).count { it.owner == input && it.name == "capture" })
		for (instruction in listOf(first, second)) {
			assertEquals("capture", (instruction.previous as MethodInsnNode).name)
			assertEquals(Opcodes.ALOAD, instruction.previous.previous.opcode)
		}
	}

	@Test
	fun shippedCaptureReadsMappedHelperFieldsButNeverReadsLwjglDeltas() {
		JarFile(System.getProperty("artemis.agentJar")).use { jar ->
			val type = jar.getInputStream(jar.getJarEntry("$input.class")).use { read(it.readBytes()) }
			val capture = type.methods.single { it.name == "capture" && it.desc == "(Ljava/lang/Object;)V" }
			assertFalse(calls(capture).any { it.owner == "org/lwjgl/input/Mouse" })
			val fields = capture.instructions.toArray().filterIsInstance<FieldInsnNode>()
			val mappings = RuntimeMappings.obfuscated
			for (name in listOf("deltaX", "deltaY")) {
				assertTrue(fields.any { it.opcode == Opcodes.GETFIELD && it.owner == mappings[owner] && it.name == mappings.field(owner, name) && it.desc == "I" })
			}
		}
	}

	private fun calls(method: MethodNode) = method.instructions.toArray().filterIsInstance<MethodInsnNode>()

	private fun read(bytes: ByteArray) = ClassNode().also { ClassReader(bytes).accept(it, 0) }
}
