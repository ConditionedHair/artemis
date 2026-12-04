package com.github.conditioner.artemis.feature.itemphysics

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.DroppedItemTransformer

/** Makes dropped items lie flat and rotate in flight when enabled. */
open class ItemPhysicsMod : ConfigurableMod(hashMapOf(), emptyList()), ModDescriptor {
    init {
        instance = this
        addTransformer(DroppedItemTransformer())
    }

    override val displayName: String = "Item Physics"

    override val id: String = "ItemPhysics"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        @get:JvmStatic
        var instance: ItemPhysicsMod? = null
            private set
    }
}
