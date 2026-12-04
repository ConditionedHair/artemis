package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.feature.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Controls whether armour shares the entity's red damage-tint pass. */
@Hook("bkn")
open class ArmorAnimationTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "b", desc = "()Z")
        fun patchTextureCombining(method: MethodNode) {
            val replacement = InsnList()
            replacement.add(
                MethodInsnNode(
                    INVOKESTATIC,
                    ArmorAnimationTransformer::class.java.name.replace('.', '/'),
                    "shouldCombineTextures",
                    "()Z",
                    false,
                )
            )
            replacement.add(InsnNode(IRETURN))
            method.instructions.insert(replacement)
        }

        /** True only while the mod and its red-armour option are both enabled. */
        @JvmStatic
        fun shouldCombineTextures(): Boolean =
            LegacyAnimationsMod.instance!!.settings.getInt("redarmor") == 1 &&
                LegacyAnimationsMod.instance!!.settings.getBoolean("enabled")
    }
}
