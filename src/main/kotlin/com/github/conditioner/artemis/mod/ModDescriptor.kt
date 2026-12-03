package com.github.conditioner.artemis.mod

/** Metadata supplied by built-in mods, independent of their mutable settings. */
interface ModDescriptor {
    val displayName: String

    val id: String

    val supportedVersions: Array<String>
}
