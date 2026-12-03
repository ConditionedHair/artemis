package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.game.RenderGuiEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("bfk")
open class WorldRendererTransformer : ClassTransformer() {
    companion object {
        @Patch(name = "a", desc = "(FJ)V")
        @JvmStatic
        fun transformUpdateCameraAndRender(method: MethodNode) {
            for (instruction in method.instructions.toArray()) {
                if (instruction.opcode == Opcodes.RETURN) {
                    method.instructions.insertBefore(
                        instruction,
                        MethodInsnNode(
                            Opcodes.INVOKESTATIC,
                            WorldRendererTransformer::class.java.name.replace('.', '/'),
                            "callRenderGuiEvent",
                            "()V",
                            false,
                        ),
                    )
                }
            }
        }

        @JvmStatic
        fun callRenderGuiEvent() {
            ArtemisClient.events.post(RenderGuiEvent())
        }
    }
}
