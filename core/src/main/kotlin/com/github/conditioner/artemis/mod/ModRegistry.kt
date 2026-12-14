package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.settings.ModSettingsStore

/** Startup-thread registry for built-in mods. Queries return snapshots in registration order. */
object ModRegistry {
	private val mods = mutableListOf<LoadedMod<out Mod>>()

	/** Historical built-in display order. */
	@JvmStatic
	fun registerBuiltIns() {
		for (factory in BuiltInMods.factories) {
			val mod = factory.createFor(ArtemisClient.version.versionString) ?: continue
			require(mod is ModDescriptor) { "Built-in mods must declare metadata" }
			mods.add(InternalMod(mod))
		}
	}

	@JvmStatic
	@Suppress("UNCHECKED_CAST")
	fun <T : Mod> findLoadedMods(type: Class<T>): List<LoadedMod<T>> =
		mods.filter { type.isInstance(it.mod) }.map { it as LoadedMod<T> }

	/** First wrapper with the same concrete mod class, or null if not loaded. */
	@JvmStatic
	@Suppress("UNCHECKED_CAST")
	fun <T : Mod> findRegistration(mod: T): LoadedMod<T>? =
		mods.firstOrNull { it.mod.javaClass == mod.javaClass } as LoadedMod<T>?

	@JvmStatic
	fun <T : Mod> findMods(type: Class<T>): List<T> =
		mods.filter { type.isInstance(it.mod) }.map { type.cast(it.mod) }

	@JvmStatic
	fun restoreSettings() {
		for (loaded in mods) {
			val mod = loaded.mod as? ConfigurableMod ?: continue
			mod.settings = ModSettingsStore.loadSettings(loaded, mod.settings.asMap())
		}
	}
}
