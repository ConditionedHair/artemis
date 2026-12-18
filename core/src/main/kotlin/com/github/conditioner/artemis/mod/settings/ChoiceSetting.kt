package com.github.conditioner.artemis.mod.settings

interface Labeled {
	val label: String
}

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

		fun labels(): List<String> = options.map(labelOf)
	}
