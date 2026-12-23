package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.TextField

abstract class ParsedTextSettingControl<T>(text: String, private val setting: Setting<T>) :
	SettingsContent(text) {
	protected abstract fun parse(text: String): T?

	override fun createView(width: Double): Element {
		val field = TextField(setting.value.toString()) { next -> parse(next)?.let { setting.value = it } }
		field.onUpdate = { if (!field.focused) field.value = setting.value.toString() }
		return settingRow(text, width, field)
	}
}

class TextSettingControl(text: String, setting: Setting<String>) :
	ParsedTextSettingControl<String>(text, setting) {
	override fun parse(text: String): String = text
}

class IntegerSettingControl(text: String, setting: Setting<Int>, private val range: IntRange) :
	ParsedTextSettingControl<Int>(text, setting) {
	override fun parse(text: String): Int? = text.toIntOrNull()?.coerceIn(range)
}
