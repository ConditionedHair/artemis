package com.github.conditioner.artemis.instrumentation

import com.github.conditioner.artemis.mapping.Mappings
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.*

class TransformerTest {
	@Hook("fixture/Target")
	class TestPatch : ClassTransformer() {
		companion object {
			@JvmStatic
			@Patch(name = "value", desc = "()I")
			fun patch(method: MethodNode) {
				method.instructions.clear()
				method.instructions.add(InsnNode(Opcodes.ICONST_5))
				method.instructions.add(InsnNode(Opcodes.IRETURN))
			}
		}
	}

	@Hook("net.minecraft.entity.Entity")
	class ReadablePatch : ClassTransformer() {
		@Patch(name = "hitByEntity", desc = "(Lnet/minecraft/entity/Entity;)Z")
		fun patch(method: MethodNode) = TestPatch.patch(method)
	}

	@Hook("net.optifine.shaders.gui.GuiSliderShaderOption")
	class ExternalPatch : ClassTransformer() {
		@Patch(name = "mouseDragged", desc = "(Lnet/minecraft/client/Minecraft;II)V")
		fun patch(method: MethodNode) {
			method.instructions.insert(InsnNode(Opcodes.NOP))
		}

		@Patch(
			name = "mouseDragged",
			desc = "(Lnet/minecraft/client/Minecraft;II)V",
			owner = "net/minecraft/client/gui/GuiButton",
		)
		fun vanillaOverridePatch(method: MethodNode) = patch(method)
	}

	private fun fixture(
		methodName: String,
		owner: String = "fixture/Target",
		descriptor: String = "()I",
	): ByteArray {
		val writer = ClassWriter(0)
		writer.visit(
			Opcodes.V1_8,
			Opcodes.ACC_PUBLIC,
			owner,
			null,
			"java/lang/Object",
			null,
		)
		val method =
			writer.visitMethod(
				Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
				methodName,
				descriptor,
				null,
				null,
			)
		method.visitCode()
		if (descriptor.endsWith("V")) method.visitInsn(Opcodes.RETURN)
		else {
			method.visitInsn(Opcodes.ICONST_1)
			method.visitInsn(Opcodes.IRETURN)
		}
		method.visitMaxs(1, 0)
		method.visitEnd()
		writer.visitEnd()
		return writer.toByteArray()
	}

	@Test
	fun classLoadingCallbackDoesNotWaitForTheRegistrationMonitor() {
		val field = Transformer::class.java.getDeclaredField("TRANSFORMERS")
		field.isAccessible = true
		val monitor = field.get(null)
		val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
		try {
			synchronized(monitor) {
				val result =
					executor.submit<ByteArray> {
						Transformer(null)
							.transform(null, "unrelated/Class", null, null, byteArrayOf(1))
					}
				assertArrayEquals(
					byteArrayOf(1),
					result.get(2, java.util.concurrent.TimeUnit.SECONDS),
				)
			}
		} finally {
			executor.shutdownNow()
		}
	}

	@Test
	fun nonTargetIsReturnedWithoutParsing() {
		val invalid = byteArrayOf(1, 2, 3)
		assertSame(invalid, Transformer().transform(null, "other/Class", null, null, invalid))
		assertSame(invalid, Transformer().transform(null, null, null, null, invalid))
	}

	@Test
	fun patchesMatchingMethodAndLeavesMissingMethodUntouched() {
		val patch = TestPatch()
		Transformer.addTransformer(patch)
		try {
			val original = fixture("value")
			val transformed = Transformer().transform(null, "fixture/Target", null, null, original)
			val type =
				object : ClassLoader() {
					fun loadFixture(): Class<*> =
						defineClass("fixture.Target", transformed, 0, transformed.size)
				}
					.loadFixture()
			assertEquals(5, type.getMethod("value").invoke(null))
			val missing = fixture("untouched")
			assertSame(
				missing,
				Transformer().transform(null, "fixture/Target", null, null, missing),
			)
		} finally {
			Transformer.removeTransformer(patch)
		}
	}

	@Test
	fun obfuscatedAnnotationsMatchConfiguredReadableNames() {
		val patch = TestPatch()
		val mappings =
			Mappings(
				ByteArrayInputStream(
					("fixture/Target: readable/Target\n" + "     value()I -> mappedValue\n")
						.toByteArray(StandardCharsets.UTF_8)
				)
			)
		Transformer.addTransformer(patch)
		try {
			val transformed =
				Transformer(mappings)
					.transform(null, "readable/Target", null, null, fixture("mappedValue"))
			val node = ClassNode()
			ClassReader(transformed).accept(node, 0)
			assertEquals(Opcodes.ICONST_5, node.methods[0].instructions.first.opcode)
		} finally {
			Transformer.removeTransformer(patch)
		}
	}

	@Test
	fun readableAnnotationsMatchBothRuntimeNamespacesAndCustomMappings() {
		val patch = ReadablePatch()
		val named = Mappings(ByteArrayInputStream(byteArrayOf()))
		val partial = Mappings("pk: custom/Entity\n".byteInputStream())
		val custom =
			Mappings(
				ByteArrayInputStream(
					("pk: custom/Entity\n" + "     l(Lpk;)Z -> customHit\n")
						.toByteArray(StandardCharsets.UTF_8)
				)
			)
		Transformer.addTransformer(patch)
		try {
			for ((mappings, owner, name) in
			listOf(
				Triple(null, "pk", "l"),
				Triple(named, "net/minecraft/entity/Entity", "hitByEntity"),
				Triple(partial, "custom/Entity", "l"),
				Triple(custom, "custom/Entity", "customHit"),
			)) {
				val descriptor = "(L$owner;)Z"
				val original = fixture(name, owner, descriptor)
				val transformed = Transformer(mappings).transform(null, owner, null, null, original)
				val node = ClassNode()
				ClassReader(transformed).accept(node, 0)
				assertEquals(name, node.methods[0].name)
				assertEquals(descriptor, node.methods[0].desc)
				assertEquals(Opcodes.ICONST_5, node.methods[0].instructions.first.opcode)
				val wrongDescriptor = fixture(name, owner, "()Z")
				assertSame(
					wrongDescriptor,
					Transformer(mappings).transform(null, owner, null, null, wrongDescriptor),
				)
			}
		} finally {
			Transformer.removeTransformer(patch)
		}
	}

	@Test
	fun externalOwnersKeepExplicitNamesAndMapReadableDescriptorTypes() {
		val patch = ExternalPatch()
		val owner = "net/optifine/shaders/gui/GuiSliderShaderOption"
		val named = Mappings(ByteArrayInputStream(byteArrayOf()))
		val custom =
			Mappings(
				ByteArrayInputStream(
					("avs: custom/Button\n" +
						"     b(Lave;II)V -> customDrag\n" +
						"ave: custom/Minecraft\n")
						.toByteArray(StandardCharsets.UTF_8)
				)
			)
		Transformer.addTransformer(patch)
		try {
			for ((mappings, name, descriptor) in
			listOf(
				Triple(null, "mouseDragged", "(Lave;II)V"),
				Triple(null, "b", "(Lave;II)V"),
				Triple(named, "mouseDragged", "(Lnet/minecraft/client/Minecraft;II)V"),
				Triple(custom, "customDrag", "(Lcustom/Minecraft;II)V"),
			)) {
				val original = fixture(name, owner, descriptor)
				val transformed = Transformer(mappings).transform(null, owner, null, null, original)
				val node = ClassNode()
				ClassReader(transformed).accept(node, 0)
				assertEquals(Opcodes.NOP, node.methods[0].instructions.first.opcode)
			}
		} finally {
			Transformer.removeTransformer(patch)
		}
	}

	@Test
	fun mapsArrayDescriptorsAndSymbolicReferencesButNotStrings() {
		val mappings =
			Mappings(
				ByteArrayInputStream(
					("a: readable/LongName\n" + "     x(La;)La; -> call\n" + "     f -> field\n")
						.toByteArray(StandardCharsets.UTF_8)
				)
			)
		assertEquals(
			"([[Lreadable/LongName;[IJ)[Lreadable/LongName;",
			Transformer.mapMethodDescriptor("([[La;[IJ)[La;", mappings),
		)
		assertEquals(
			"(Ljava/lang/Integer;)V",
			Transformer.mapMethodDescriptor("(Ljava/lang/Integer;)V", mappings),
		)
		val node = ClassNode()
		ClassReader(fixture("value")).accept(node, 0)
		val method = node.methods[0]
		method.instructions.insert(LdcInsnNode("a"))
		method.instructions.insert(TypeInsnNode(Opcodes.CHECKCAST, "[[La;"))
		method.instructions.insert(
			MethodInsnNode(Opcodes.INVOKESTATIC, "a", "x", "(La;)La;", false)
		)
		Transformer().applyMappings(node, mappings)
		val call = node.methods[0].instructions.first as MethodInsnNode
		assertEquals("readable/LongName", call.owner)
		assertEquals("call", call.name)
		assertEquals("(Lreadable/LongName;)Lreadable/LongName;", call.desc)
		assertEquals("[[Lreadable/LongName;", (call.next as TypeInsnNode).desc)
		assertEquals("a", (call.next.next as LdcInsnNode).cst)
	}
}
