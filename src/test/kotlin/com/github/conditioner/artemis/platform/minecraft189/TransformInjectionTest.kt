package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.chat.ChatRendererTransformer
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewTransformer
import com.github.conditioner.artemis.mod.impl.itemphysics.DroppedItemTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.ArmorAnimationTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.HandAnimationTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.HudAnimationTransformer
import com.github.conditioner.artemis.mod.impl.reach.AttackDistanceTransformer
import com.github.conditioner.artemis.perf.FramePhaseHooks
import com.github.conditioner.artemis.platform.minecraft189.transform.ClientLifecycleTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ContainerScreenTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.EntityLivingBaseTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.GuiIngameTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.WorldRendererTransformer
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Instruction-level regression tests for patch bodies without a dedicated behaviour suite. */
class TransformInjectionTest {
	@Before
	fun useBundledMappings() {
		ArtemisClient::class.java.getDeclaredField("mappings").apply {
			isAccessible = true
			set(null, null)
		}
	}

	@Test
	fun localPlayerLookUsesTheImmediateCameraYaw() {
		val method =
			MethodNode().apply {
				name = "getLook"
				desc = "(F)Lnet/minecraft/util/Vec3;"
			}
		EntityLivingBaseTransformer.patchPlayerLookVector(method)
		val instructions = method.instructions.toArray()
		val mappings = RuntimeMappings.obfuscated
		assertEquals(8, instructions.size)
		assertEquals(ALOAD, instructions[0].opcode)
		assertEquals(0, (instructions[0] as VarInsnNode).`var`)
		val playerCheck = instructions[1] as TypeInsnNode
		assertEquals(INSTANCEOF, playerCheck.opcode)
		assertEquals(mappings["net/minecraft/client/entity/EntityPlayerSP"], playerCheck.desc)
		val vanillaLook = instructions[2] as JumpInsnNode
		assertEquals(IFEQ, vanillaLook.opcode)
		assertEquals(ALOAD, instructions[3].opcode)
		assertEquals(FLOAD, instructions[4].opcode)
		assertEquals(1, (instructions[4] as VarInsnNode).`var`)
		val superLook = instructions[5] as MethodInsnNode
		assertEquals(INVOKESPECIAL, superLook.opcode)
		assertEquals(mappings["net/minecraft/entity/Entity"], superLook.owner)
		assertEquals("getLook", superLook.name)
		assertEquals("(F)Lnet/minecraft/util/Vec3;", superLook.desc)
		assertEquals(ARETURN, instructions[6].opcode)
		assertSame(vanillaLook.label, instructions[7])
	}

	@Test
	fun droppedItemPatchReplacesOnlyTheVanillaTranslationAndRotation() {
		val rotate =
			RuntimeMappings.obfuscated.method(
				"net/minecraft/client/renderer/GlStateManager",
				"rotate",
				"(FFFF)V",
			)
		val method = MethodNode()
		method.instructions.add(VarInsnNode(ALOAD, 1))
		method.instructions.add(VarInsnNode(DLOAD, 2))
		method.instructions.add(VarInsnNode(DLOAD, 4))
		method.instructions.add(VarInsnNode(FLOAD, 16))
		method.instructions.add(VarInsnNode(DLOAD, 6))
		method.instructions.add(VarInsnNode(FLOAD, 15))
		method.instructions.add(VarInsnNode(FLOAD, 8))
		method.instructions.add(
			MethodInsnNode(
				INVOKESTATIC,
				"net/minecraft/client/renderer/GlStateManager",
				rotate,
				"(FFFF)V",
				false,
			)
		)
		method.instructions.add(InsnNode(RETURN))
		DroppedItemTransformer.patchItemTransform(method)
		val instructions = method.instructions.toArray().toList()
		val calls = instructions.filterIsInstance<MethodInsnNode>()
		assertTrue("Vanilla rotation must be removed", calls.none { it.name == rotate })
		val hook = calls.single { it.name == "applyItemTransform" }
		assertEquals(INVOKESTATIC, hook.opcode)
		assertEquals(Type.getInternalName(DroppedItemTransformer::class.java), hook.owner)
		assertEquals("(Ljava/lang/Object;DDFDFF)V", hook.desc)
		assertEquals(hook, instructions[7])
		assertEquals(ALOAD, instructions[0].opcode)
		assertEquals(1, (instructions[0] as VarInsnNode).`var`)
		// The original translation load is retained after the replacement block.
		assertEquals(ALOAD, instructions[8].opcode)
		assertEquals(DLOAD, instructions[9].opcode)
		assertEquals(2, (instructions[9] as VarInsnNode).`var`)
		assertEquals(RETURN, instructions.last().opcode)
	}

	@Test
	fun firstPersonPatchRewritesOnlyTheFirstFourItemTransformCalls() {
		val transform =
			RuntimeMappings.obfuscated.method(
				"net/minecraft/client/renderer/ItemRenderer",
				"transformFirstPersonItem",
				"(FF)V",
			)
		val method = MethodNode()
		repeat(5) {
			method.instructions.add(InsnNode(NOP))
			method.instructions.add(VarInsnNode(ALOAD, 0))
			method.instructions.add(VarInsnNode(FLOAD, 2))
			method.instructions.add(VarInsnNode(FLOAD, 3))
			method.instructions.add(
				MethodInsnNode(
					INVOKEVIRTUAL,
					"net/minecraft/client/renderer/ItemRenderer",
					transform,
					"(FF)V",
					false,
				)
			)
		}
		HandAnimationTransformer.patchFirstPersonItem(method)
		val calls = method.instructions.filterIsInstance<MethodInsnNode>()
		assertEquals(4, calls.count { it.name == "applyFirstPersonTransform" })
		val remaining = calls.single { it.name == transform }
		assertEquals(INVOKEVIRTUAL, remaining.opcode)
		for (call in calls.filter { it.name == "applyFirstPersonTransform" }) {
			assertEquals(INVOKESTATIC, call.opcode)
			assertEquals(Type.getInternalName(HandAnimationTransformer::class.java), call.owner)
			assertEquals("(Ljava/lang/Object;FF)V", call.desc)
			assertEquals(FLOAD, call.previous.opcode)
			assertEquals(4, (call.previous as VarInsnNode).`var`)
		}
	}

	@Test
	fun hudOverlayHookRunsBeforeTheNativeHudFrame() {
		val method = MethodNode()
		HudAnimationTransformer.patchGameOverlay(method)
		val hook = method.instructions.first as MethodInsnNode
		assertEquals(INVOKESTATIC, hook.opcode)
		assertEquals(Type.getInternalName(HudAnimationTransformer::class.java), hook.owner)
		assertEquals("updateBlockHitSwing", hook.name)
		assertEquals("()V", hook.desc)
	}

	@Test
	fun lifecycleHooksFireOnStartAndShutdown() {
		val start = MethodNode()
		val firstReturn = InsnNode(RETURN)
		val secondReturn = InsnNode(RETURN)
		start.instructions.add(firstReturn)
		start.instructions.add(InsnNode(IRETURN))
		start.instructions.add(secondReturn)
		ClientLifecycleTransformer.transformStartGame(start)
		val startHooks = start.instructions.filterIsInstance<MethodInsnNode>()
		assertEquals(2, startHooks.size)
		assertTrue(startHooks.all { it.name == "callStartGameEvent" && it.desc == "()V" })
		assertSame(firstReturn, startHooks[0].next)
		assertSame(secondReturn, startHooks[1].next)

		val shutdown = MethodNode()
		shutdown.instructions.add(InsnNode(RETURN))
		ClientLifecycleTransformer.transformShutdownMinecraftApplet(shutdown)
		val close = shutdown.instructions.first as MethodInsnNode
		assertEquals("callCloseGameEvent", close.name)
		assertEquals(Type.getInternalName(ClientLifecycleTransformer::class.java), close.owner)
		assertEquals(RETURN, close.next.opcode)
	}

	@Test
	fun containerCloseHookReportsTheScreenInstance() {
		val method = MethodNode()
		ContainerScreenTransformer.transformOnGuiClosed(method)
		val instructions = method.instructions.toArray()
		assertEquals(ALOAD, instructions[0].opcode)
		assertEquals(0, (instructions[0] as VarInsnNode).`var`)
		val hook = instructions[1] as MethodInsnNode
		assertEquals("onClose", hook.name)
		assertEquals("(Ljava/lang/Object;)V", hook.desc)
		assertEquals(Type.getInternalName(ContainerScreenTransformer::class.java), hook.owner)
	}

	@Test
	fun attackEventReceivesTheVictimAndAttacker() {
		val method = MethodNode()
		AttackDistanceTransformer.hitByEntity(method)
		val instructions = method.instructions.toArray()
		assertEquals(ALOAD, instructions[0].opcode)
		assertEquals(0, (instructions[0] as VarInsnNode).`var`)
		assertEquals(ALOAD, instructions[1].opcode)
		assertEquals(1, (instructions[1] as VarInsnNode).`var`)
		val hook = instructions[2] as MethodInsnNode
		assertEquals("onHitByEntity", hook.name)
		assertEquals("(Ljava/lang/Object;Ljava/lang/Object;)V", hook.desc)
		assertEquals(Type.getInternalName(AttackDistanceTransformer::class.java), hook.owner)
	}

	@Test
	fun renderGuiEventPrecedesEveryNormalReturn() {
		val method = MethodNode()
		val firstReturn = InsnNode(RETURN)
		val secondReturn = InsnNode(RETURN)
		method.instructions.add(firstReturn)
		method.instructions.add(InsnNode(IRETURN))
		method.instructions.add(secondReturn)
		WorldRendererTransformer.transformUpdateCameraAndRender(method)
		val hooks = method.instructions.filterIsInstance<MethodInsnNode>()
		assertEquals(2, hooks.size)
		assertTrue(hooks.all { it.name == "callRenderGuiEvent" && it.desc == "()V" })
		assertEquals(INVOKESTATIC, hooks[0].opcode)
		assertSame(firstReturn, hooks[0].next)
		assertSame(secondReturn, hooks[1].next)
	}

	@Test
	fun legacyArmourGateRequiresTheModAndTheRedArmourOption() {
		val mod = LegacyAnimationsMod()
		mod.settings["redArmor"] = 1
		mod.settings["enabled"] = false
		assertFalse(ArmorAnimationTransformer.shouldCombineTextures())
		mod.settings["enabled"] = true
		mod.settings["redArmor"] = 0
		assertFalse(ArmorAnimationTransformer.shouldCombineTextures())
		mod.settings["redArmor"] = 1
		assertTrue(ArmorAnimationTransformer.shouldCombineTextures())
	}

	@Test
	fun chatGatesMatchTheirVanillaDefaultsAndToggles() {
		val mod = ChatOptimizationsMod()
		mod.settings["enabled"] = false
		mod.settings["chatBackground"] = 0
		assertEquals(1, ChatRendererTransformer.chatBackgroundScalar)
		assertTrue(ChatRendererTransformer.shouldDrawTextShadow())
		mod.settings["enabled"] = true
		assertEquals(0, ChatRendererTransformer.chatBackgroundScalar)
		mod.settings["chatBackground"] = 1
		assertEquals(1, ChatRendererTransformer.chatBackgroundScalar)
		assertTrue(ChatRendererTransformer.shouldDrawTextShadow())
		mod.settings["textShadow"] = 0
		assertFalse(ChatRendererTransformer.shouldDrawTextShadow())
	}

	@Test
	fun fovFallsBackToVanillaInterpolationWhenCustomisationIsDisabled() {
		val mod = FieldOfViewMod()
		mod.settings["customizableFov"] = 0
		assertEquals(60.0F, FieldOfViewTransformer.calculateFov(80.0F, 0.5F, 1.0F, 0.5F), 0.0F)
		assertEquals(49.0F, FieldOfViewTransformer.calculateFov(70.0F, 0.8F, 0.4F, 0.25F), 0.0F)
	}

	@Test
	fun overlayPhaseMarksEveryGuiIngameReturn() {
		val owner = Type.getInternalName(FramePhaseHooks::class.java)
		val method = MethodNode()
		method.instructions.add(InsnNode(NOP))
		method.instructions.add(InsnNode(RETURN))
		method.instructions.add(InsnNode(RETURN))
		GuiIngameTransformer.patchOverlay(method)
		val instructions = method.instructions.toArray().toList()
		val start = instructions.first() as MethodInsnNode
		assertEquals(INVOKESTATIC, start.opcode)
		assertEquals(owner, start.owner)
		assertEquals("overlayStart", start.name)
		assertEquals("()V", start.desc)
		assertEquals(2, instructions.count { it is MethodInsnNode && it.name == "overlayEnd" })
		instructions.filter { it.opcode == RETURN }.forEach { exit ->
			val mark = exit.previous as MethodInsnNode
			assertEquals(owner, mark.owner)
			assertEquals("overlayEnd", mark.name)
		}
	}

	@Test
	fun overlayPhasePatchSurvivesRepeatedTransformation() {
		val method = MethodNode()
		method.instructions.add(InsnNode(RETURN))
		GuiIngameTransformer.patchOverlay(method)
		GuiIngameTransformer.patchOverlay(method)
		val calls = method.instructions.filterIsInstance<MethodInsnNode>()
		assertEquals(1, calls.count { it.name == "overlayStart" })
		assertEquals(1, calls.count { it.name == "overlayEnd" })
	}
}
