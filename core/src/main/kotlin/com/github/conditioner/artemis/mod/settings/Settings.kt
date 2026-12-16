package com.github.conditioner.artemis.mod.settings

import java.awt.Color

/**
 * A mod's declared settings and their live persisted [values].
 *
 * Declare each setting once, as a property of the mod, with the factories below. The key passed to
 * a factory is only the setting's name in the settings file, so it must never change once released.
 * Each factory fixes the persisted representation, which existing settings files depend on.
 */
class Settings internal constructor(private val ownerName: () -> String?) {
	private val declared = LinkedHashMap<String, Setting<*>>()
	private var migration: (SettingValues) -> SettingValues = { it }

	/**
	 * The live persisted values, replaced when settings are loaded. Assigning runs the migration
	 * registered with [migrate]; the initial values never need one.
	 */
	var values = SettingValues()
		set(value) {
			field = migration(value)
		}

	/** Fresh defaults for every declared setting, in their persisted representation. */
	fun defaults(): Map<String, Any?> =
		declared.values.associateTo(LinkedHashMap()) { it.key to it.defaultStored() }

	/** Rewrites values as they are assigned, such as resetting files from an older schema. */
	fun migrate(migration: (SettingValues) -> SettingValues) {
		this.migration = migration
	}

	private fun <S : Setting<*>> declare(setting: S): S {
		require(declared.put(setting.key, setting) == null) {
			"Setting ${setting.key} is declared twice in ${ownerName()}"
		}
		values.declare(setting.key, setting.defaultStored())
		return setting
	}

	private fun <T> declare(
		key: String,
		createStored: () -> Any?,
		decode: (Any?) -> T,
		encode: (T) -> Any?,
	): Setting<T> = declare(Setting(this, key, createStored, decode, encode))

	@Suppress("UNCHECKED_CAST")
	private fun <T> stored(key: String, default: () -> T): Setting<T> =
		declare(key, default, { it as T }, { it })

	fun boolean(key: String, default: Boolean): Setting<Boolean> = stored(key) { default }

	/** A boolean persisted as 0/1, as older settings files store toggles. */
	fun booleanAsInt(key: String, default: Boolean): Setting<Boolean> =
		declare(key, { if (default) 1 else 0 }, { it != 0 }, { if (it) 1 else 0 })

	fun int(key: String, default: Int): Setting<Int> = stored(key) { default }

	fun double(key: String, default: Double): Setting<Double> = stored(key) { default }

	fun string(key: String, default: String): Setting<String> = stored(key) { default }

	fun color(key: String, default: Color): Setting<Color> = stored(key) { default }

	/**
	 * Any other type the settings file can hold, persisted as itself. [default] runs per use so
	 * mutable defaults are never shared.
	 */
	fun <T> custom(key: String, default: () -> T): Setting<T> = stored(key, default)

	/** A value persisted in another representation, such as a list stored as text. */
	fun <T, S> mapped(
		key: String,
		default: T,
		decode: (S) -> T,
		encode: (T) -> S,
	): Setting<T> {
		@Suppress("UNCHECKED_CAST")
		return declare(key, { encode(default) }, { decode(it as S) }, { encode(it) })
	}

	/** An enum choice labelled by its [Labeled.label], persisted as its ordinal. */
	fun <E> choice(key: String, default: E): ChoiceSetting<E> where E : Enum<E>, E : Labeled =
		choice(key, default) { it.label }

	/** An enum choice with labels specific to this mod, persisted as its ordinal. */
	fun <E : Enum<E>> choice(key: String, default: E, label: (E) -> String): ChoiceSetting<E> =
		choice(key, default, default.declaringJavaClass.enumConstants.toList(), label)

	/** A choice among [options], persisted as the chosen option's index in [options]. */
	fun <T> choice(
		key: String,
		default: T,
		options: List<T>,
		label: (T) -> String,
	): ChoiceSetting<T> = declare(ChoiceSetting(this, key, default, options, label))

	/** A numbered choice whose value is the index of the chosen label. */
	fun choice(key: String, default: Int, vararg labels: String): ChoiceSetting<Int> =
		choice(key, default, labels.indices.toList()) { labels[it] }

	/** `<prefix>Color`, `<prefix>Alpha` and `<prefix>Chroma`. */
	fun colorStyle(
		prefix: String,
		color: Color,
		alpha: Int = 255,
		chroma: Boolean = false,
	): ColorStyle =
		ColorStyle(
			prefix,
			color(prefix + "Color", color),
			int(prefix + "Alpha", alpha),
			boolean(prefix + "Chroma", chroma),
		)
}
