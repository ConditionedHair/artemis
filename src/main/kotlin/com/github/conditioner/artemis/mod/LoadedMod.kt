package com.github.conditioner.artemis.mod

/** Registry entry exposing a constructed mod and its discovery metadata. */
interface LoadedMod<T : Mod> {
    val displayName: String

    val id: String

    val mod: T

    val supportedVersions: Array<String>
}
