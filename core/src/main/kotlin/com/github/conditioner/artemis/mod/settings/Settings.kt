package com.github.conditioner.artemis.mod.settings

import java.awt.Color

class Settings internal constructor(private val ownerName: () -> String?) {
	private val declared = LinkedHashMap<String, Setting<*>>()
	private var migration: (SettingValues) -> SettingValues = { it }

	var values = SettingValues()
		set(value) {
			field = migration(value)
		}

	fun defaults(): Map<String, Any?> =
		declared.values.associateTo(LinkedHashMap()) { it.key to it.defaultStored() }

	fun reset(kept: Set<Setting<*>>) = declared.values.filter { it !in kept }.forEach { it.reset() }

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

	fun booleanAsInt(key: String, default: Boolean): Setting<Boolean> =
		declare(key, { if (default) 1 else 0 }, { it != 0 }, { if (it) 1 else 0 })

	fun int(key: String, default: Int): Setting<Int> = stored(key) { default }

	fun double(key: String, default: Double): Setting<Double> = stored(key) { default }

	fun string(key: String, default: String): Setting<String> = stored(key) { default }

	fun color(key: String, default: Color): Setting<Color> = stored(key) { default }

	fun <T> custom(key: String, default: () -> T): Setting<T> = stored(key, default)

	fun <T, S> mapped(
		key: String,
		default: T,
		decode: (S) -> T,
		encode: (T) -> S,
	): Setting<T> {
		@Suppress("UNCHECKED_CAST")
		return declare(key, { encode(default) }, { decode(it as S) }, { encode(it) })
	}

	fun <E> choice(key: String, default: E): ChoiceSetting<E> where E : Enum<E>, E : Labeled =
		choice(key, default) { it.label }

	fun <E : Enum<E>> choice(key: String, default: E, label: (E) -> String): ChoiceSetting<E> =
		choice(key, default, default.declaringJavaClass.enumConstants.toList(), label)

	fun <T> choice(
		key: String,
		default: T,
		options: List<T>,
		label: (T) -> String,
	): ChoiceSetting<T> = declare(ChoiceSetting(this, key, default, options, label))

	fun choice(key: String, default: Int, vararg labels: String): ChoiceSetting<Int> =
		choice(key, default, labels.indices.toList()) { labels[it] }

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
