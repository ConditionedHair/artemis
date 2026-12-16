package com.github.conditioner.artemis.mod.settings

/** A choice with its own display label, such as an enum constant shown in a selector. */
interface Labeled {
	val label: String
}

/** A setting restricted to [options], persisted as the option's index. */
class ChoiceSetting<T>
	internal constructor(
		owner: Settings,
		key: String,
		default: T,
		val options: List<T>,
		private val labelOf: (T) -> String,
	) :
	Setting<T>(
			owner,
			key,
			{ options.indexOf(default) },
			// Out-of-range indices from older or edited files clamp, as the selector always did.
			{ options[((it as? Int) ?: options.indexOf(default)).coerceIn(0, options.lastIndex)] },
			{ options.indexOf(it) },
		) {
		init {
			require(options.isNotEmpty()) { "Choice setting $key needs at least one option" }
			require(default in options) { "Default for choice setting $key must be an option" }
		}

		var index: Int
			get() = options.indexOf(value)
			set(index) {
				value = options[index.coerceIn(0, options.lastIndex)]
			}

		fun label(option: T): String = labelOf(option)

		/** Labels in option order. */
		fun labels(): List<String> = options.map(labelOf)
	}
