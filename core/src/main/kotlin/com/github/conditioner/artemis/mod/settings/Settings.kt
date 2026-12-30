package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.IntegerSettingControl
import com.github.conditioner.artemis.ui.settings.control.KeySettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsContent
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsHeading
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class Settings internal constructor(private val ownerName: () -> String?) {
	private class DeclaredSection(val heading: String?, val section: SettingsSection)

	private val declared = LinkedHashMap<String, Setting<*>>()
	private val declaredSections = mutableListOf<DeclaredSection>()
	private val colorStyles = mutableListOf<ColorStyle>()
	private var adoptedLook: Setting<Int>? = null
	private var migration: (SettingValues) -> SettingValues = { it }

	var values = SettingValues()
		set(value) {
			field = migration(value)
		}

	val sections: List<SettingsSection>
		get() =
			declaredSections
				.filterNot { it.section.isEmpty }
				.flatMap { listOfNotNull(it.heading?.let(::SettingsHeading), it.section) }

	fun defaults(): Map<String, Any?> =
		declared.values.associateTo(LinkedHashMap()) { it.key to it.defaultStored() }

	fun reset(kept: Set<Setting<*>>) = declared.values.filter { it !in kept && it !== adoptedLook }.forEach { it.reset() }

	fun migrate(migration: (SettingValues) -> SettingValues) {
		val earlier = this.migration
		this.migration = { earlier(migration(it)) }
	}

	fun adoptLook(look: (SettingValues) -> List<Setting<*>>) {
		val adopted = int("adoptedLook", 0)
		adoptedLook = adopted
		migrate { values ->
			if (values[adopted.key] != CURRENT_LOOK) {
				val colors = colorStyles.flatMap { listOf(it.color, it.alpha, it.chroma) }
				for (setting in look(values) + colors) values[setting.key] = setting.defaultStored()
				values[adopted.key] = CURRENT_LOOK
			}
			values
		}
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

	fun boolean(
		key: String,
		default: Boolean,
		title: String? = null,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<Boolean> =
		stored(key) { default }.titled(title, versions, shownWhen, ::BooleanSettingControl)

	fun booleanAsInt(
		key: String,
		default: Boolean,
		title: String? = null,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<Boolean> =
		declare(key, { if (default) 1 else 0 }, { it != 0 }, { if (it) 1 else 0 })
			.titled(title, versions, shownWhen, ::BooleanSettingControl)

	fun int(key: String, default: Int): Setting<Int> = stored(key) { default }

	fun int(
		key: String,
		default: Int,
		title: String,
		range: IntRange,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<Int> =
		int(key, default).titled(title, versions, shownWhen) { text, setting ->
			IntegerSettingControl(text, setting, range)
		}

	fun double(key: String, default: Double): Setting<Double> = stored(key) { default }

	fun double(
		key: String,
		default: Double,
		title: String,
		range: ClosedFloatingPointRange<Double>,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<Double> = double(key, default).also { show(it, title, range, versions, shownWhen) }

	fun string(
		key: String,
		default: String,
		title: String? = null,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<String> = stored(key) { default }.titled(title, versions, shownWhen, ::TextSettingControl)

	fun key(
		key: String,
		default: KeyMapping,
		title: String? = null,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): Setting<KeyMapping> =
		mapped(
			key,
			default,
			{ name: String -> KeyMapping.entries.firstOrNull { it.name == name } ?: default },
			KeyMapping::name,
		)
			.titled(title, versions, shownWhen, ::KeySettingControl)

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

	fun <E> choice(
		key: String,
		default: E,
		title: String? = null,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): ChoiceSetting<E> where E : Enum<E>, E : Labeled =
		choice(key, default, title, default.declaringJavaClass.enumConstants.toList(), { it.label }, versions, shownWhen)

	fun <T> choice(
		key: String,
		default: T,
		title: String?,
		options: List<T>,
		label: (T) -> String,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): ChoiceSetting<T> =
		declare(ChoiceSetting(this, key, default, options, label))
			.titled(title, versions, shownWhen, ::ChoiceSettingControl)

	fun choice(
		key: String,
		default: Int,
		title: String?,
		labels: List<String>,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): ChoiceSetting<Int> =
		choice(key, default, title, labels.indices.toList(), { labels[it] }, versions, shownWhen)

	fun colorStyle(
		prefix: String,
		color: Color,
		title: String? = null,
		alpha: Int = 255,
		chroma: Boolean = false,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	): ColorStyle =
		ColorStyle(
			prefix,
			stored(prefix + "Color") { color },
			int(prefix + "Alpha", alpha),
			boolean(prefix + "Chroma", chroma),
		)
			.also(colorStyles::add)
			.titled(title, versions, shownWhen, ::ColorSettingControl)

	fun group(heading: String? = null, section: SettingsSection = SettingsGroup()) {
		declaredSections.add(DeclaredSection(heading, section))
	}

	fun hint(text: String, versions: List<GameVersion> = GameVersion.supported) =
		add(SettingsLabel(text), versions)

	fun show(
		colors: ColorStyle,
		title: String,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	) = add(ColorSettingControl(title, colors), versions, shownWhen)

	fun show(
		setting: Setting<Double>,
		title: String,
		range: ClosedFloatingPointRange<Double>,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	) = add(SliderSettingControl(title, setting, range), versions, shownWhen)

	fun add(
		control: SettingsContent,
		versions: List<GameVersion> = GameVersion.supported,
		shownWhen: (() -> Boolean)? = null,
	) {
		if (declaredSections.lastOrNull()?.section !is SettingsGroup) group()
		(declaredSections.last().section as SettingsGroup).add(control, versions, shownWhen)
	}

	private fun <S> S.titled(
		title: String?,
		versions: List<GameVersion>,
		shownWhen: (() -> Boolean)?,
		control: (String, S) -> SettingsContent,
	): S = also { if (title != null) add(control(title, it), versions, shownWhen) }

	private companion object {
		const val CURRENT_LOOK = 1
	}
}
