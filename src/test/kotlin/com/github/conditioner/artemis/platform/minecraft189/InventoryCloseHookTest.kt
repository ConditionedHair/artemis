package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ContainerScreenTransformer
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.VarInsnNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier
import org.objectweb.asm.Type

class InventoryCloseHookTest {
	private val hookOwner = Type.getInternalName(ContainerScreenTransformer::class.java)

	@Test
	fun registeredTransformerHooksTheRealContainerScreenCloseAtHeadWithTheScreenInstance() {
		val original = clientClass("ayl")
		val before = original.methods.single { it.name == "m" && it.desc == "()V" }
		val patch =
			Minecraft189Platform()
				.transformers
				.filterIsInstance<ContainerScreenTransformer>()
				.single()
		Transformer.addTransformer(patch)
		val transformed =
			try {
				val bytes = clientBytes("ayl")
				ClassNode().also {
					ClassReader(Transformer(null).transform(null, "ayl", null, null, bytes))
						.accept(it, 0)
				}
			} finally {
				Transformer.removeTransformer(patch)
			}
		val close = transformed.methods.single { it.name == "m" && it.desc == "()V" }
		val load = close.instructions.first as VarInsnNode
		assertEquals(Opcodes.ALOAD, load.opcode)
		assertEquals(0, load.`var`)
		val hook = load.next as MethodInsnNode
		assertEquals(Opcodes.INVOKESTATIC, hook.opcode)
		assertEquals(hookOwner, hook.owner)
		assertEquals("onClose", hook.name)
		assertEquals("(Ljava/lang/Object;)V", hook.desc)
		assertArrayEquals(
			before.instructions.toArray().map { it.opcode }.toTypedArray(),
			close.instructions.toArray().drop(2).map { it.opcode }.toTypedArray(),
		)
		assertEquals(
			1,
			transformed.methods.sumOf { method ->
				method.instructions.toArray().filterIsInstance<MethodInsnNode>().count {
					it.owner == hookOwner
				}
			},
		)
		Analyzer(BasicVerifier()).analyze(transformed.name, close)
	}

	@Test
	fun vanillaCloseResetsPlayerContainerBeforeGuiCallbackButScreenKeepsItsOwnContainer() {
		val chest = clientClass("ayr")
		assertEquals("ayl", chest.superName)
		assertFalse(chest.methods.any { it.name == "m" && it.desc == "()V" })
		val closePlayer = clientClass("bew").methods.single { it.name == "q" && it.desc == "()V" }
		val calls = closePlayer.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val reset =
			calls.single {
				it.opcode == Opcodes.INVOKESPECIAL && it.name == "n" && it.desc == "()V"
			}
		val display =
			calls.single { it.owner == "ave" && it.name == "a" && it.desc == "(Laxu;)V" }
		assertTrue(calls.indexOf(reset) < calls.indexOf(display))
		val resetBody = clientClass("wn").methods.single { it.name == "n" && it.desc == "()V" }
		assertTrue(
			resetBody.instructions.toArray().filterIsInstance<FieldInsnNode>().any {
				it.opcode == Opcodes.PUTFIELD && it.name == "bk" && it.desc == "Lxi;"
			}
		)
		val closeGui = clientClass("ayl").methods.single { it.name == "m" && it.desc == "()V" }
		val instructions = closeGui.instructions.toArray().toList()
		val container =
			instructions.filterIsInstance<FieldInsnNode>().single {
				it.name == "h" && it.desc == "Lxi;"
			}
		val cleanup =
			instructions.filterIsInstance<MethodInsnNode>().single {
				it.owner == "xi" && it.name == "b" && it.desc == "(Lwn;)V"
			}
		assertTrue(instructions.indexOf(container) < instructions.indexOf(cleanup))
	}

	@Test
	fun vanillaDisplayCallsTheClosingScreenBeforeReplacingIt() {
		val display =
			clientClass("ave").methods.single { it.name == "a" && it.desc == "(Laxu;)V" }
		val instructions = display.instructions.toArray().toList()
		val callback =
			instructions.filterIsInstance<MethodInsnNode>().single {
				it.owner == "axu" && it.name == "m" && it.desc == "()V"
			}
		val replacement =
			instructions.filterIsInstance<FieldInsnNode>().single {
				it.opcode == Opcodes.PUTFIELD && it.desc == "Laxu;"
			}
		assertTrue(instructions.indexOf(callback) < instructions.indexOf(replacement))
	}

	@Test
	fun shippedBridgeKeepsTheObjectDescriptorAndTrackerReadsTheClosingScreensContainer() {
		JarFile(System.getProperty("artemis.agentJar")).use { jar ->
			fun type(name: String): ClassNode =
				ClassNode().also { node ->
					jar.getInputStream(jar.getJarEntry("$name.class")).use {
						ClassReader(it).accept(node, 0)
					}
				}
			val bridge =
				type(hookOwner).methods.single {
					it.name == "onClose" && it.desc == "(Ljava/lang/Object;)V"
				}
			assertTrue(bridge.access and Opcodes.ACC_STATIC != 0)
			val tracker = type(Type.getInternalName(Minecraft189EnderChestTracker::class.java))
			val close =
				tracker.methods.single {
					it.name == "onClose" && it.desc == "(Ljava/lang/Object;)V"
				}
			val fields = close.instructions.toArray().filterIsInstance<FieldInsnNode>()
			assertTrue(fields.any { it.name == "h" && it.desc == "Lxi;" })
			assertFalse(fields.any { it.name == "bk" && it.desc == "Lxi;" })
		}
	}

	private fun clientClass(owner: String): ClassNode =
		ClassNode().also { ClassReader(clientBytes(owner)).accept(it, 0) }

	private fun clientBytes(owner: String): ByteArray =
		JarFile(System.getProperty("artemis.clientJar")).use { jar ->
			jar.getInputStream(jar.getJarEntry("$owner.class")).use { it.readBytes() }
		}
}
