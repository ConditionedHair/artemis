package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.platform.minecraft189.transform.JumpTransformer
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode
import org.objectweb.asm.Type

class KeystrokesInputTest {
	private var now = 0L
	private val bindings = mutableMapOf(Keybind.ATTACK to -100, Keybind.USE to -99)
	private val state = KeystrokesInputState({ bindings[it] ?: 0 }, { now })

	@Test
	fun countsBothActionsUsingCurrentMouseOrKeyboardBindings() {
		state.press(-100)
		state.press(-99)
		state.press(-100)
		assertEquals(2, state.cps(Keybind.ATTACK))
		assertEquals(1, state.cps(Keybind.USE))
		assertEquals(0, state.cps(Keybind.JUMP))

		bindings[Keybind.ATTACK] = 30
		assertEquals(0, state.cps(Keybind.ATTACK))
		state.press(-100)
		state.press(30)
		state.press(30, repeat = true)
		assertEquals(1, state.cps(Keybind.ATTACK))
	}

	@Test
	fun unboundActionsNeverCountAndSharedBindingsCountForBothActions() {
		bindings[Keybind.ATTACK] = 0
		state.press(0)
		state.press(-100)
		assertEquals(0, state.cps(Keybind.ATTACK))
		bindings[Keybind.ATTACK] = -99
		state.press(-99)
		assertEquals(1, state.cps(Keybind.ATTACK))
		assertEquals(1, state.cps(Keybind.USE))
	}

	@Test
	fun rollingSecondExpiresEachPressIndividually() {
		state.press(-100)
		now = 500_000_000L
		state.press(-100)
		now = 999_999_999L
		assertEquals(2, state.cps(Keybind.ATTACK))
		now = 1_000_000_000L
		assertEquals(1, state.cps(Keybind.ATTACK))
		now = 1_500_000_000L
		assertEquals(0, state.cps(Keybind.ATTACK))
	}

	@Test
	fun lastPressSurvivesExpiryButNotRebindingOrReset() {
		assertNull(state.lastPress(Keybind.ATTACK))
		state.press(-100)
		now = 2_000_000_000L
		assertEquals(0, state.cps(Keybind.ATTACK))
		assertEquals(0L, state.lastPress(Keybind.ATTACK))
		bindings[Keybind.ATTACK] = 30
		assertNull(state.lastPress(Keybind.ATTACK))
		state.press(30)
		assertEquals(now, state.lastPress(Keybind.ATTACK))
		state.reset()
		assertNull(state.lastPress(Keybind.ATTACK))
	}

	@Test
	fun heldJumpPulsesOnlyAfterAnActualJumpAndRetriggers() {
		assertFalse(state.jumpShown(true, now))
		state.jump()
		assertTrue(state.jumpShown(true, now))
		assertFalse(state.jumpShown(false, now))
		now = 149_999_999L
		assertTrue(state.jumpShown(true, now))
		now = 150_000_000L
		assertFalse(state.jumpShown(true, now))
		state.jump()
		assertTrue(state.jumpShown(true, now))
	}

	@Test
	fun resetClearsPressHistoryAndJumpPulse() {
		state.press(-100)
		state.jump()
		state.reset()
		assertEquals(0, state.cps(Keybind.ATTACK))
		assertFalse(state.jumpShown(true, now))
	}

	@Test
	fun jumpPatchPassesTheJumpingEntityBeforeEachNormalReturn() {
		val method = MethodNode(Opcodes.ACC_PROTECTED, "bF", "()V", null, null)
		method.instructions.add(InsnNode(Opcodes.NOP))
		method.instructions.add(InsnNode(Opcodes.RETURN))
		JumpTransformer.patchJump(method)
		val instructions = method.instructions.toArray()
		assertEquals(4, instructions.size)
		assertEquals(Opcodes.ALOAD, instructions[1].opcode)
		assertEquals(0, (instructions[1] as VarInsnNode).`var`)
		val call = instructions[2] as MethodInsnNode
		assertEquals(Opcodes.INVOKESTATIC, call.opcode)
		assertEquals(Type.getInternalName(JumpTransformer::class.java), call.owner)
		assertEquals("onJump", call.name)
		assertEquals("(Ljava/lang/Object;)V", call.desc)
		assertEquals(Opcodes.RETURN, instructions[3].opcode)
	}
}
