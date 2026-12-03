package com.github.conditioner.artemis.feature.attackdelay

import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.ModDescriptor

/** Always-on local-player look-vector correction for Minecraft 1.8.9. */
open class AttackDelayFixMod : Mod(), ModDescriptor {
    init {
        addTransformer(EntityLivingBaseTransformer())
    }

    override val displayName: String = "MouseDelayFix"

    override val id: String = "MouseDelayFix"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")
}
