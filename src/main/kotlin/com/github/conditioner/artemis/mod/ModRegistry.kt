package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.armor.ArmorHud
import com.github.conditioner.artemis.feature.attackdelay.AttackDelayFixMod
import com.github.conditioner.artemis.feature.borderless.BorderlessWindowMod
import com.github.conditioner.artemis.feature.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.feature.clickrate.ClickRateHud
import com.github.conditioner.artemis.feature.coordinates.CoordinatesHud
import com.github.conditioner.artemis.feature.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.feature.framerate.FrameRateHud
import com.github.conditioner.artemis.feature.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.feature.keystrokes.KeystrokesHud
import com.github.conditioner.artemis.feature.latency.LatencyHud
import com.github.conditioner.artemis.feature.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.feature.movement.ToggleMovementMod
import com.github.conditioner.artemis.feature.potions.PotionEffectsHud
import com.github.conditioner.artemis.feature.reach.ReachDistanceHud
import com.github.conditioner.artemis.instrumentation.Transformer
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.resource.ImageResources
import java.io.File
import java.io.IOException
import java.lang.instrument.Instrumentation
import java.net.URL
import java.util.jar.JarFile

/** Startup-thread registry. Queries return mutable snapshots in registration order. */
object ModRegistry {
    private val mods = mutableListOf<LoadedMod<out Mod>>()

    /** Validates metadata before loading trusted code into the runtime's classloader. */
    @JvmStatic
    fun loadExternalMods(instrumentation: Instrumentation?, files: List<File>?) {
        if (files == null) return
        for (file in files) loadExternalMod(instrumentation, file)
    }

    private fun loadExternalMod(instrumentation: Instrumentation?, file: File) {
        var jar: JarFile? = null
        var retained = false
        try {
            val base = file.toURI().toURL()
            val info = ExternalModMetadata(URL("jar:$base!/mod.info"))
            if (
                !isCompatible(
                    info.get("Versions")!!.split('/').dropLastWhile { it.isEmpty() }.toTypedArray()
                )
            )
                return
            val opened = JarFile(file)
            jar = opened
            Transformer.appendJar(instrumentation, opened)
            val type =
                Class.forName(info.get("Main-Class"), true, ModRegistry::class.java.classLoader)
                    .asSubclass(Mod::class.java)
            val external = ExternalMod(type.getDeclaredConstructor().newInstance(), opened, info)
            retained = register(external)
            if (retained) registerExternalResources(base, opened)
        } catch (failure: ReflectiveOperationException) {
            reportLoadFailure(file, failure)
        } catch (failure: IOException) {
            reportLoadFailure(file, failure)
        } catch (failure: RuntimeException) {
            reportLoadFailure(file, failure)
        } catch (failure: LinkageError) {
            reportLoadFailure(file, failure)
        } finally {
            if (jar != null && !retained) {
                try {
                    jar.close()
                } catch (failure: IOException) {
                    failure.printStackTrace(System.err)
                }
            }
        }
    }

    private fun reportLoadFailure(file: File, failure: Throwable) {
        System.err.println("[Artemis] Cannot load external mod $file: $failure")
        failure.printStackTrace(System.err)
    }

    private fun registerExternalResources(base: URL, jar: JarFile) {
        val entries = jar.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.name.endsWith(".png")) {
                // ImageResources owns and closes every supplied stream.
                ImageResources.addResourceToLoad(
                    URL("jar:$base!/${entry.name}"),
                    jar.getInputStream(entry),
                )
            }
        }
    }

    private fun isCompatible(versions: Array<String>): Boolean =
        versions.contains(ArtemisClient.version.versionString)

    /** Historical built-in display order. */
    @JvmStatic
    fun registerBuiltIns() {
        register(InternalMod(ArmorHud()))
        register(InternalMod(ClickRateHud()))
        register(InternalMod(FieldOfViewMod()))
        register(InternalMod(FrameRateHud()))
        register(InternalMod(CoordinatesHud()))
        register(InternalMod(ItemPhysicsMod()))
        register(InternalMod(KeystrokesHud()))
        register(InternalMod(AttackDelayFixMod()))
        register(InternalMod(LegacyAnimationsMod()))
        register(InternalMod(ChatOptimizationsMod()))
        register(InternalMod(LatencyHud()))
        register(InternalMod(PotionEffectsHud()))
        register(InternalMod(ReachDistanceHud()))
        register(InternalMod(ToggleMovementMod()))
        register(InternalMod(BorderlessWindowMod()))
    }

    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    fun <T : Mod> findLoadedMods(type: Class<T>): ArrayList<LoadedMod<T>> {
        val matches = arrayListOf<LoadedMod<T>>()
        for (loaded in mods) {
            if (type.isInstance(loaded.mod)) matches.add(loaded as LoadedMod<T>)
        }
        return matches
    }

    /** First wrapper with the same concrete mod class, or null if not loaded. */
    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    fun <T : Mod> findRegistration(mod: T): LoadedMod<T>? {
        for (loaded in mods) {
            if (loaded.mod.javaClass == mod.javaClass) return loaded as LoadedMod<T>
        }
        return null
    }

    @JvmStatic
    fun <T : Mod> findMods(type: Class<T>): ArrayList<T> {
        val matches = arrayListOf<T>()
        for (loaded in mods) {
            if (type.isInstance(loaded.mod)) matches.add(type.cast(loaded.mod))
        }
        return matches
    }

    /** Registers compatible wrappers without deduplication. Select the runtime version first. */
    @JvmStatic
    fun register(loaded: LoadedMod<out Mod>): Boolean {
        if (!isCompatible(loaded.supportedVersions)) return false
        mods.add(loaded)
        return true
    }

    @JvmStatic
    fun restoreSettings() {
        for (loaded in mods) {
            val mod = loaded.mod
            if (mod is ConfigurableMod) {
                mod.settings = ModSettingsStore.loadSettings(loaded, mod.settings.asMap())
            }
        }
    }
}
