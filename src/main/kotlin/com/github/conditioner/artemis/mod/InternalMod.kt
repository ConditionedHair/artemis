package com.github.conditioner.artemis.mod

/** Adapts a built-in mod's metadata to the common registry entry contract. */
open class InternalMod<T>(override val mod: T) : LoadedMod<T> where T : Mod, T : ModDescriptor {
    override val displayName: String
        get() = mod.displayName

    override val id: String
        get() = mod.id

    override val supportedVersions: Array<String>
        get() = mod.supportedVersions
}
