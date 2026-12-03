package com.github.conditioner.artemis.mod

import java.io.File
import java.util.jar.JarFile

/** A registered external mod, its validated metadata and its retained JAR. */
open class ExternalMod<T : Mod>(
    override val mod: T,
    /** Retained handle, which must stay open while the mod is in use. */
    open val jar: JarFile,
    private val modInfo: ExternalModMetadata,
) : LoadedMod<T> {
    override val displayName: String
        get() = modInfo["Name"]!!

    override val id: String
        get() = File(jar.name).name.replace(".jar", "")

    override val supportedVersions: Array<String>
        get() = modInfo["Versions"]!!.split('/').dropLastWhile { it.isEmpty() }.toTypedArray()
}
