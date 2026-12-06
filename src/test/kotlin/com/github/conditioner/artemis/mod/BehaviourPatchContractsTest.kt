package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mapping.Mappings
import com.github.conditioner.artemis.platform.minecraft189.transform.ArmorAnimationTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ChatRendererTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.DroppedItemTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.EntityLivingBaseTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.FieldOfViewTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.HandAnimationTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.HudAnimationTransformer
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*
import org.objectweb.asm.Type

class BehaviourPatchContractsTest {
	@Test
	fun readableHookContractsResolveToOriginalObfuscatedSignatures() {
		assertHook(FieldOfViewTransformer::class.java, "bfk", "a", "(FZ)F")
		assertHook(DroppedItemTransformer::class.java, "bjf", "a", "(Luz;DDDFLboq;)I")
		assertHook(EntityLivingBaseTransformer::class.java, "pr", "d", "(F)Laui;")
		assertHook(HudAnimationTransformer::class.java, "avo", "a", "(F)V")
		assertHook(HandAnimationTransformer::class.java, "bfn", "a", "(F)V")
		assertHook(ArmorAnimationTransformer::class.java, "bkn", "b", "()Z")
		assertHook(ChatRendererTransformer::class.java, "avt", "a", "(I)V")
	}

	@Test
	fun fovPatchReplacesTheVanillaCalculationAndHasNoPersistentSearchState() {
		val first = fovFixture()
		val second = fovFixture()
		FieldOfViewTransformer.patchFovCalculation(first)
		FieldOfViewTransformer.patchFovCalculation(second)
		assertEquals(first.instructions.size(), second.instructions.size())
		assertEquals(11, first.instructions.size())
		// The replacement must fill the removed vanilla slot, not run before its
		// insertion point and let the surviving vanilla store overwrite it.
		assertEquals(NOP, first.instructions.first.opcode)
		assertEquals(FLOAD, first.instructions.first.next.opcode)
		assertEquals(4, (first.instructions.first.next as VarInsnNode).`var`)
		val call = findCall(first, "calculateFov")
		assertEquals("(FFFF)F", call.desc)
		assertEquals(INVOKESTATIC, call.opcode)
		assertEquals(Type.getInternalName(FieldOfViewTransformer::class.java), call.owner)
		assertEquals(FSTORE, call.next.opcode)
		assertEquals(4, (call.next as VarInsnNode).`var`)
	}

	@Test
	fun gameplayInjectionHonoursCustomOwnersAndMemberNames() {
		val field = ArtemisClient::class.java.getDeclaredField("mappings").apply { isAccessible = true }
		val previous = field.get(null)
		try {
			field.set(null, Mappings(("bfk: custom/Renderer\n" +
				" x -> customCurrent\n y -> customPrevious\n").byteInputStream()))
			val method = fovFixture()
			FieldOfViewTransformer.patchFovCalculation(method)
			val fields = method.instructions.toArray().filterIsInstance<FieldInsnNode>()
			assertEquals(listOf("customPrevious", "customCurrent"), fields.map { it.name })
			assertTrue(fields.all { it.owner == "custom/Renderer" })
		} finally {
			field.set(null, previous)
		}
	}

	@Test(expected = IllegalStateException::class)
	fun missingFovPatternFailsExplicitly() {
		FieldOfViewTransformer.patchFovCalculation(MethodNode())
	}

	@Test
	fun armourPatchReturnsTheHookDecisionImmediately() {
		val method = MethodNode()
		method.instructions.add(InsnNode(ICONST_0))
		method.instructions.add(InsnNode(IRETURN))
		ArmorAnimationTransformer.patchTextureCombining(method)
		assertEquals("shouldCombineTextures", (method.instructions.first as MethodInsnNode).name)
		assertEquals(IRETURN, method.instructions.first.next.opcode)
	}

	@Test
	fun chatPatchScalesOnlyTheFirstBackgroundAndAddsTheShadowFlag() {
		val method = MethodNode()
		val firstAlpha = IntInsnNode(BIPUSH, 24)
		val secondAlpha = IntInsnNode(BIPUSH, 24)
		method.instructions.add(firstAlpha)
		method.instructions.add(secondAlpha)
		val drawString =
			MethodInsnNode(INVOKEVIRTUAL, "avn", "a", "(Ljava/lang/String;FFI)I", false)
		method.instructions.add(drawString)
		ChatRendererTransformer.patchChatRendering(method)
		assertEquals("getChatBackgroundScalar", (firstAlpha.next as MethodInsnNode).name)
		assertEquals(IMUL, firstAlpha.next.next.opcode)
		assertSame(secondAlpha, firstAlpha.next.next.next)
		assertEquals("shouldDrawTextShadow", (drawString.previous as MethodInsnNode).name)
		assertEquals("(Ljava/lang/String;FFIZ)I", drawString.desc)
	}

	private fun fovFixture(): MethodNode {
		val method = MethodNode()
		method.instructions.add(InsnNode(NOP))
		method.instructions.add(VarInsnNode(FLOAD, 4))
		method.instructions.add(VarInsnNode(ALOAD, 0))
		method.instructions.add(FieldInsnNode(GETFIELD, "bfk", "x", "F"))
		method.instructions.add(InsnNode(FMUL))
		method.instructions.add(VarInsnNode(FSTORE, 4))
		method.instructions.add(VarInsnNode(FLOAD, 4))
		method.instructions.add(InsnNode(FRETURN))
		return method
	}

	private fun findCall(method: MethodNode, name: String): MethodInsnNode {
		for (instruction in method.instructions.toArray()) {
			if (instruction is MethodInsnNode && instruction.name == name) return instruction
		}
		throw AssertionError("Missing call: $name")
	}

	private fun assertHook(type: Class<*>, target: String, name: String, descriptor: String) {
		val mappings = RuntimeMappings.obfuscated
		val owner = type.getAnnotation(Hook::class.java).value
		assertTrue(owner, owner.startsWith("net/minecraft/"))
		assertEquals(target, mappings[owner])
		val patches = type.declaredMethods.filter { it.isAnnotationPresent(Patch::class.java) }
		assertEquals(1, patches.size)
		val patch = patches.single().getAnnotation(Patch::class.java)
		assertEquals(name, mappings.method(owner, patch.name, patch.desc))
		assertEquals(descriptor, mappings.descriptor(patch.desc))
	}
}
