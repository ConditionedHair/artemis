package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.platform.minecraft189.transform.ClientLifecycleTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.JumpTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.KeystrokesInputHooks
import com.github.conditioner.artemis.platform.minecraft189.transform.ScreenInputTransformer
import java.util.jar.JarFile
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

class KeystrokesHooksTest {
    @Test
    fun rawMouseQueueIsObservedOncePerEventInGameplayAndScreens() {
        val gameplay = method("ave", "s")
        val screen = method("axu", "p")
        for (target in listOf(gameplay, screen)) {
            assertEquals(1, calls(target, "org/lwjgl/input/Mouse", "next").size)
        }
        ClientLifecycleTransformer.transformRunTick(gameplay)
        ScreenInputTransformer.handleInputHook(screen)
        for (target in listOf(gameplay, screen)) {
            assertTrue(calls(target, "org/lwjgl/input/Mouse", "next").isEmpty())
            val hook =
                calls(target, KeystrokesInput::class.java.name.replace('.', '/'), "nextMouseEvent")
                    .single()
            assertEquals("()Z", hook.desc)
            KeystrokesInputHooks.patch(target)
            assertEquals(1, calls(target, hook.owner, hook.name).size)
        }
    }

    @Test
    fun keyboardCountingHooksQueueAdvancesNotDuplicateKeyDispatches() {
        val gameplay = method("ave", "s")
        val screen = method("axu", "p")
        for (target in listOf(gameplay, screen)) {
            assertEquals(1, calls(target, "org/lwjgl/input/Keyboard", "next").size)
        }
        ClientLifecycleTransformer.transformRunTick(gameplay)
        ScreenInputTransformer.handleInputHook(screen)
        for (target in listOf(gameplay, screen)) {
            assertTrue(calls(target, "org/lwjgl/input/Keyboard", "next").isEmpty())
            val hook =
                calls(
                        target,
                        KeystrokesInput::class.java.name.replace('.', '/'),
                        "nextKeyboardEvent",
                    )
                    .single()
            assertEquals("()Z", hook.desc)
        }
        val dispatch = method("ave", "Z")
        ClientLifecycleTransformer.dispatchKeypressesHook(dispatch)
        assertTrue(
            calls(dispatch, KeystrokesInput::class.java.name.replace('.', '/'), "nextKeyboardEvent")
                .isEmpty()
        )
    }

    @Test
    fun actualLivingEntityJumpReceivesHookAtEveryReturn() {
        val jump = method("pr", "bF")
        JumpTransformer.patchJump(jump)
        assertTrue(
            calls(jump, JumpTransformer::class.java.name.replace('.', '/'), "onJump").isNotEmpty()
        )
    }

    private fun method(owner: String, name: String): MethodNode =
        JarFile(System.getProperty("artemis.clientJar")).use { jar ->
            val type = ClassNode()
            jar.getInputStream(jar.getJarEntry("$owner.class")).use {
                ClassReader(it).accept(type, 0)
            }
            type.methods.single { it.name == name && it.desc == "()V" }
        }

    private fun calls(method: MethodNode, owner: String, name: String) =
        method.instructions.toArray().filterIsInstance<MethodInsnNode>().filter {
            it.owner == owner && it.name == name
        }
}
